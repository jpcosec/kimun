(ns kimun.kernel.query.datalog
  "Pure Ring 0 Datomic-style schema, transaction/datom projection, Datalog query
   evaluator, and entity pull engine over `kimun.kernel.graph.db`. Maps normalized
   Kimun entities, propositions, relations, universal types, plugins,
   commands and hooks onto a canonical Datomic attribute model compatible with
   `kimun.kernel.ports.datalevin`."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.kernel.base.canon :as canon]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.base.ref :as ref]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.graph.hierarchy :as hierarchy]
            [kimun.kernel.graph.types :as types]))

(def kimun-schema
  "Canonical Datomic/Datalevin schema for Kimun governed knowledge graphs. A
   typed literal's entity carries `:literal/lexical` and `:literal/datatype`, a
   text with a language `:literal/lexical` and `:literal/lang`
   (`kimun.kernel.graph.literal`); an untyped scalar carries neither."
  {:entity/id          {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :entity/kind        {:db/valueType :db.type/keyword}
   :entity/label       {:db/valueType :db.type/string}
   :entity/types       {:db/valueType :db.type/string :db/cardinality :db.cardinality/many}
   :term/name          {:db/valueType :db.type/string}
   :term/ancestor      {:db/valueType :db.type/string :db/cardinality :db.cardinality/many}
   :anchor/path        {:db/valueType :db.type/string}
   :anchor/locator-edn {:db/valueType :db.type/string}
   :files/pattern      {:db/valueType :db.type/string}
   :generated/path     {:db/valueType :db.type/string}
   :literal/lexical    {:db/valueType :db.type/string}
   :literal/datatype   {:db/valueType :db.type/string}
   :literal/lang       {:db/valueType :db.type/string}
   :prop/id            {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :prop/r             {:db/valueType :db.type/string}
   :prop/a             {:db/valueType :db.type/ref}
   :prop/b             {:db/valueType :db.type/ref}
   :prop/a-id          {:db/valueType :db.type/string}
   :prop/b-id          {:db/valueType :db.type/string}
   :prop/context       {:db/valueType :db.type/string}
   :prop/at-file       {:db/valueType :db.type/string}
   :prop/at-line       {:db/valueType :db.type/long}
   :prop/source-file   {:db/valueType :db.type/string}
   :prop/seq           {:db/valueType :db.type/long}
   :prop/edn           {:db/valueType :db.type/string}
   :proposition/how    {:db/valueType :db.type/keyword}
   :proposition/by     {:db/valueType :db.type/string}
   :rel/name           {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :rel/local          {:db/valueType :db.type/string}
   :rel/context        {:db/valueType :db.type/string}
   :rel/doc            {:db/valueType :db.type/string}
   :rel/edn            {:db/valueType :db.type/string}
   :type/name          {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :type/kind          {:db/valueType :db.type/keyword}
   :type/spec-edn      {:db/valueType :db.type/string}
   :type/edn           {:db/valueType :db.type/string}
   :binding/key        {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :binding/edn        {:db/valueType :db.type/string}
   :view/name          {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :view/edn           {:db/valueType :db.type/string}
   :projection/name    {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :projection/edn     {:db/valueType :db.type/string}
   :context/name       {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :context/edn        {:db/valueType :db.type/string}
   :plugin/name        {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :plugin/doc         {:db/valueType :db.type/string}
   :plugin/spec-edn    {:db/valueType :db.type/string}
   :plugin/edn         {:db/valueType :db.type/string}
   :command/key        {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :command/plugin     {:db/valueType :db.type/string}
   :command/name       {:db/valueType :db.type/string}
   :command/doc        {:db/valueType :db.type/string}
   :command/spec-edn   {:db/valueType :db.type/string}
   :command/edn        {:db/valueType :db.type/string}
   :hook/name          {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :hook/spec-edn      {:db/valueType :db.type/string}
   :hook/edn           {:db/valueType :db.type/string}
   :meta/key           {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :meta/edn           {:db/valueType :db.type/string}
   :activity/id        {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :activity/actor     {:db/valueType :db.type/string}
   :activity/at        {:db/valueType :db.type/string}
   :activity/edn       {:db/valueType :db.type/string}})

(def ^:private many-attrs
  "Schema attributes with `:db.cardinality/many`."
  (into #{} (for [[k v] kimun-schema
                  :when (= :db.cardinality/many (:db/cardinality v))]
              k)))

(defn- cap-entity-id
  "Hashes `s` deterministically under `<prefix>sha256:<hex>` when UTF-8 length
   exceeds 200 bytes so Datalevin LMDB never hits the 511-byte key limit."
  [prefix s]
  (let [bs (.getBytes (str s) "UTF-8")]
    (if (<= (alength bs) 200)
      s
      (let [md (java.security.MessageDigest/getInstance "SHA-256")
            dig (.digest md bs)]
        (str prefix "sha256:" (apply str (map #(format "%02x" (bit-and % 0xff)) dig)))))))

(defn node-entity-id
  "Returns the deterministic Datomic `:entity/id` string for normalized `node`;
   a literal's is `kimun.kernel.base.ref/node-id` (`lit:…`), hashed when long.
   Accepts optional `host` argument (ignored when node is already canonical)."
  ([node]
   (cond
     (and (map? node) (contains? node :term))
     (str "term:" (:term node))

     (and (map? node) (contains? node :anchor))
     (let [{:keys [path locator]} (:anchor node)]
       (if (seq locator)
         (str "anchor:" path ":" (pr-str (vec locator)))
         (str "anchor:" path)))

     (and (map? node) (contains? node :files))
     (str "files:" (:files node))

     (and (map? node) (contains? node :generated))
     (str "generated:" (get-in node [:generated :path]))

     (and (map? node) (contains? node :proposition))
     (str "prop:" (:proposition node))

     (vector? node)
     (cap-entity-id "col:" (str "col:" (pr-str (mapv node-entity-id node))))

     :else
     (cap-entity-id "lit:" (ref/node-id node))))
  ([_host node]
   (node-entity-id node)))

(defn- clean-map
  "Drops entries whose values are `nil` or empty collections so Datalevin tx-data
   never contains nil attributes."
  [m]
  (into {}
        (keep (fn [[k v]]
                (when (and (some? v) (or (not (coll? v)) (seq v)))
                  [k v])))
        m))

(defn- node-entity-map
  "Builds a Datomic entity attribute map for `node` with optional bound `types`
   and hierarchy index `hidx`."
  [hidx node bound-types]
  (let [eid (node-entity-id node)
        kind (types/node-kind node)
        base {:entity/id eid
              :entity/kind kind
              :entity/types (vec (sort bound-types))}
        extra (case kind
                :term
                (let [t (:term node)
                      anc (hierarchy/ancestors hidx t)]
                  {:entity/label t
                   :term/name t
                   :term/ancestor anc})

                :anchor
                (let [{:keys [path locator]} (:anchor node)]
                  {:entity/label (if (seq locator) (str path " " (pr-str (vec locator))) path)
                   :anchor/path path
                   :anchor/locator-edn (pr-str (vec (or locator [])))})

                :files
                {:entity/label (:files node)
                 :files/pattern (:files node)}

                :generated
                (let [p (get-in node [:generated :path])]
                  {:entity/label p
                   :generated/path p})

                :proposition
                {:entity/label (:proposition node)
                 :prop/id (:proposition node)}

                :literal
                (if (map? node)
                  {:entity/label (:literal node)
                   :literal/lexical (:literal node)
                   :literal/datatype (:datatype node)
                   :literal/lang (:lang node)}
                  {:entity/label (str node)})

                :collection
                {:entity/label (pr-str (mapv node-entity-id node))}

                {:entity/label (pr-str node)})]
    (clean-map (merge base extra))))

(defn- bindings-by-eid
  "Groups `db`'s `:type-bindings` into `{eid -> #{type-name ...}}`."
  [db]
  (reduce (fn [acc {:keys [target type]}]
            (update acc (node-entity-id target) (fnil conj #{}) type))
          {}
          (vals (:type-bindings db))))

(defn db->tx-data
  "Projects immutable `db` into a vector of Datomic/Datalevin transaction maps
   conforming to `kimun-schema`. Non-proposition nodes are emitted before
   propositions so `:prop/a` and `:prop/b` lookup refs resolve in one pass.
   Each proposition says how it is known and who said it
   (docs/v2/principios.md, principle 6): `:proposition/how`, the keyword
   `kimun.kernel.graph.db` stores (`:declared`, `:observed`, …), and
   `:proposition/by`, its author string when it has one."
  ([db] (db->tx-data nil db {}))
  ([host db] (db->tx-data host db {}))
  ([_host db {:keys [seq-offset] :or {seq-offset 0}}]
   (let [seq-base (long seq-offset)
         hidx (hierarchy/db-index db)
         by-eid (bindings-by-eid db)
         declared-prop-ids (into #{} (map (fn [p] (str "prop:" (:id p)))) (:propositions db))
         non-prop-nodes (reduce
                         (fn [acc p]
                           (let [a (:a p)
                                 b (:b p)
                                 aid (node-entity-id a)
                                 bid (node-entity-id b)]
                             (cond-> acc
                               (not (contains? declared-prop-ids aid)) (assoc aid a)
                               (not (contains? declared-prop-ids bid)) (assoc bid b))))
                         (into {}
                               (for [{:keys [target]} (vals (:type-bindings db))
                                     :let [eid (node-entity-id target)]
                                     :when (not (contains? declared-prop-ids eid))]
                                 [eid target]))
                         (:propositions db))
         entity-tx (mapv (fn [eid]
                           (node-entity-map hidx (get non-prop-nodes eid) (get by-eid eid)))
                         (sort (keys non-prop-nodes)))
         rel-tx (mapv (fn [qname]
                        (let [r (get-in db [:relations qname])]
                          (clean-map {:rel/name qname
                                      :rel/local (:name r)
                                      :rel/context (:context r)
                                      :rel/doc (:doc r)
                                      :rel/edn (pr-str r)})))
                      (sort (keys (:relations db))))
         type-tx (mapv (fn [tname]
                         (let [t (get-in db [:types tname])]
                           (clean-map {:type/name tname
                                       :type/kind (get-in t [:spec :kind])
                                       :type/spec-edn (pr-str (:spec t))
                                       :type/edn (pr-str t)})))
                       (sort (keys (:types db))))
         binding-tx (mapv (fn [[target tname]]
                            (let [entry (get-in db [:type-bindings [target tname]])]
                              {:binding/key (cap-entity-id "bind:" (str (node-entity-id target) "|" tname))
                               :binding/edn (pr-str {:key [target tname] :entry entry})}))
                          (sort-by #(vector (node-entity-id (first %)) (second %))
                                   (keys (:type-bindings db))))
         view-tx (mapv (fn [vname]
                         (let [v (get-in db [:views vname])]
                           {:view/name vname
                            :view/edn (pr-str v)}))
                       (sort (keys (:views db))))
         proj-tx (mapv (fn [pname]
                         (let [pr (get-in db [:projections pname])]
                           {:projection/name pname
                            :projection/edn (pr-str pr)}))
                       (sort (keys (:projections db))))
         ctx-tx (mapv (fn [cname]
                        (let [c (get-in db [:contexts cname])]
                          {:context/name cname
                           :context/edn (pr-str c)}))
                      (sort (keys (:contexts db))))
         plugin-tx (mapv (fn [pname]
                           (let [pl (get-in db [:plugins pname])]
                             (clean-map {:plugin/name pname
                                         :plugin/doc (get-in pl [:spec :doc])
                                         :plugin/spec-edn (pr-str (:spec pl))
                                         :plugin/edn (pr-str pl)})))
                         (sort (keys (:plugins db))))
         cmd-tx (mapv (fn [ckey]
                        (let [c (get-in db [:commands ckey])]
                          (clean-map {:command/key ckey
                                      :command/plugin (:plugin c)
                                      :command/name (:name c)
                                      :command/doc (get-in c [:spec :doc])
                                      :command/spec-edn (pr-str (:spec c))
                                      :command/edn (pr-str c)})))
                      (sort (keys (:commands db))))
         hook-tx (mapv (fn [hname]
                         (let [h (get-in db [:hooks hname])]
                           {:hook/name hname
                            :hook/spec-edn (pr-str (assoc (:spec h) :doc (:doc h)))
                            :hook/edn (pr-str h)}))
                       (sort (keys (:hooks db))))
         meta-tx (cond-> []
                   (:store-namespace db)
                   (conj {:meta/key "kimun:store-namespace"
                          :meta/edn (pr-str (:store-namespace db))})
                   (seq (:store-links db))
                   (conj {:meta/key "kimun:store-links"
                          :meta/edn (pr-str (:store-links db))}))
         prop-tx (vec (map-indexed
                       (fn [idx {:keys [id r a b context at how by source] :as p}]
                         (let [eid (str "prop:" id)
                               aid (node-entity-id a)
                               bid (node-entity-id b)
                               src-file (db/prop-source-file p)]
                           (clean-map {:entity/id eid
                                       :entity/kind :proposition
                                       :entity/label (str "(" r " " (node-entity-id a) " " (node-entity-id b) ")")
                                       :entity/types (vec (sort (get by-eid eid)))
                                       :prop/id id
                                       :prop/r r
                                       :prop/a [:entity/id aid]
                                       :prop/b [:entity/id bid]
                                       :prop/a-id aid
                                       :prop/b-id bid
                                       :prop/context context
                                       :prop/at-file (:file at)
                                       :prop/at-line (when (integer? (:line at)) (long (:line at)))
                                       :prop/source-file src-file
                                       :prop/seq (+ seq-base (long idx))
                                       :prop/edn (pr-str p)
                                       :proposition/how how
                                       :proposition/by by})))
                       (:propositions db)))]
     (vec (concat entity-tx rel-tx type-tx binding-tx view-tx proj-tx ctx-tx plugin-tx cmd-tx hook-tx meta-tx prop-tx)))))

(defn tx-maps->db
  "Losslessly hydrates a pure canonical Ring 0 kernel `db` map from a sequence
   of `db->tx-data` entity maps (e.g. pulled from Datalevin LMDB)."
  [tx-maps]
  (let [raw-props (->> tx-maps
                       (filter :prop/edn)
                       (sort-by (juxt #(or (:prop/seq %) Long/MAX_VALUE)
                                      #(or (:prop/id %) "")))
                       (mapv #(edn/read-string (:prop/edn %))))
        prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) raw-props)
        relations (into {} (keep (fn [m] (when-let [s (:rel/edn m)]
                                           [(:rel/name m) (edn/read-string s)]))) tx-maps)
        types (into {} (keep (fn [m] (when-let [s (:type/edn m)]
                                       [(:type/name m) (edn/read-string s)]))) tx-maps)
        type-bindings (into {} (keep (fn [m]
                                       (when-let [s (:binding/edn m)]
                                         (let [{:keys [key entry]} (edn/read-string s)]
                                           [key entry]))))
                            tx-maps)
        views (into {} (keep (fn [m] (when-let [s (:view/edn m)]
                                       [(:view/name m) (edn/read-string s)]))) tx-maps)
        projections (into {} (keep (fn [m] (when-let [s (:projection/edn m)]
                                             [(:projection/name m) (edn/read-string s)]))) tx-maps)
        contexts (into {} (keep (fn [m] (when-let [s (:context/edn m)]
                                          [(:context/name m) (edn/read-string s)]))) tx-maps)
        plugins (into {} (keep (fn [m] (when-let [s (:plugin/edn m)]
                                         [(:plugin/name m) (edn/read-string s)]))) tx-maps)
        commands (into {} (keep (fn [m] (when-let [s (:command/edn m)]
                                          [(:command/key m) (edn/read-string s)]))) tx-maps)
        hooks (into {} (keep (fn [m] (when-let [s (:hook/edn m)]
                                       [(:hook/name m) (edn/read-string s)]))) tx-maps)
        metas (into {} (keep (fn [m] (when (and (:meta/key m) (:meta/edn m))
                                       [(:meta/key m) (edn/read-string (:meta/edn m))]))) tx-maps)
        base {:relations relations
              :propositions raw-props
              :prop-index prop-index
              :types types
              :type-bindings type-bindings
              :views views
              :projections projections
              :plugins plugins
              :commands commands}]
    (cond-> base
      (seq hooks) (assoc :hooks hooks)
      (seq contexts) (assoc :contexts contexts)
      (get metas "kimun:store-namespace") (assoc :store-namespace (get metas "kimun:store-namespace"))
      (seq (get metas "kimun:store-links")) (assoc :store-links (get metas "kimun:store-links")))))

(defn- tx-map->datoms
  "Flattens a single `tx-data` map into `[eid attr val]` datom triples."
  [m]
  (let [eid (or (:entity/id m)
                (some-> (:rel/name m) #(str "rel:" %))
                (some-> (:type/name m) #(str "type:" %))
                (:binding/key m)
                (some-> (:view/name m) #(str "view:" %))
                (some-> (:projection/name m) #(str "proj:" %))
                (some-> (:context/name m) #(str "ctx:" %))
                (some-> (:plugin/name m) #(str "plugin:" %))
                (some-> (:command/key m) #(str "cmd:" %))
                (some-> (:hook/name m) #(str "hook:" %))
                (:meta/key m)
                (:activity/id m))]
    (for [[k v] m
          val (if (contains? many-attrs k) v [v])
          :let [resolved (if (and (contains? #{:prop/a :prop/b} k)
                                  (vector? val)
                                  (= :entity/id (first val)))
                           (second val)
                           val)]]
      [eid k resolved])))

(defn db->datoms
  "Projects immutable `db` into a deterministic vector of `[eid attr val]` datoms
   for pure Ring 0 Datalog queries and `pull`."
  ([db] (db->datoms nil db))
  ([host db]
   (vec (mapcat tx-map->datoms (db->tx-data host db)))))

;; ---------------------------------------------------------------------------
;; Pure Ring 0 Datalog Evaluator + Pull
;; ---------------------------------------------------------------------------

(defn build-indexes
  "Builds `:eav`, `:aev`, and `:ave` lookup maps from a sequence of `[e a v]` datoms."
  [datoms]
  (reduce (fn [idx [e a v]]
            (-> idx
                (update-in [:eav e a] (fnil conj #{}) v)
                (update-in [:aev a e] (fnil conj #{}) v)
                (update-in [:ave a v] (fnil conj #{}) e)))
          {:eav {} :aev {} :ave {}}
          datoms))

(defn- qvar?
  "True when `x` is a Datalog query variable symbol (`?foo`)."
  [x]
  (and (symbol? x) (str/starts-with? (name x) "?")))

(defn- wildcard?
  "True when `x` is the `_` wildcard symbol."
  [x]
  (= '_ x))

(defn- parse-query-form
  "Parses a Datomic-style vector or map query into `{:find :in :where :find-mode :find-vars}`."
  [query]
  (let [m (cond
            (map? query)
            query

            (vector? query)
            (loop [xs query cur nil acc {}]
              (if-not (seq xs)
                acc
                (let [x (first xs)]
                  (if (keyword? x)
                    (recur (rest xs) x (assoc acc x []))
                    (if cur
                      (recur (rest xs) cur (update acc cur conj x))
                      (err/raise :datalog/invalid-query
                                 (str "unexpected token before keyword in query: " (pr-str x))
                                 {:query query :token x}))))))

            :else
            (err/raise :datalog/invalid-query
                       (str "Datalog query must be a vector or map, got " (pr-str query))
                       {:query query}))
        find-clauses (:find m)]
    (when-not (seq find-clauses)
      (err/raise :datalog/invalid-query "Datalog query requires a :find clause" {:query query}))
    (let [[mode vars]
          (cond
            (and (= 2 (count find-clauses)) (= '. (second find-clauses)))
            [:scalar [(first find-clauses)]]

            (and (= 1 (count find-clauses)) (vector? (first find-clauses)))
            (let [v (first find-clauses)]
              (if (and (= 2 (count v)) (= '... (second v)))
                [:coll [(first v)]]
                [:tuple v]))

            :else
            [:rel (vec find-clauses)])]
      {:find-mode mode
       :find-vars vars
       :in (or (:in m) '[$])
       :where (vec (or (:where m) []))})))

(defn- bind-pattern-slot
  "Matches datom element `actual` against `pat` under `env`; returns updated `env` or nil."
  [env pat actual]
  (cond
    (wildcard? pat) env
    (qvar? pat) (if (contains? env pat)
                  (when (= (get env pat) actual) env)
                  (assoc env pat actual))
    :else (when (= pat actual) env)))

(defn- match-data-pattern
  "Evaluates one `[e a v]` pattern against `idx` for a single `env` map."
  [idx env pattern]
  (let [[pe pa pv] (take 3 (concat pattern '[_ _ _]))
        re (if (and (qvar? pe) (contains? env pe)) (get env pe) pe)
        ra (if (and (qvar? pa) (contains? env pa)) (get env pa) pa)
        rv (if (and (qvar? pv) (contains? env pv)) (get env pv) pv)
        eb? (and (not (qvar? re)) (not (wildcard? re)))
        ab? (and (not (qvar? ra)) (not (wildcard? ra)))
        vb? (and (not (qvar? rv)) (not (wildcard? rv)))
        candidates
        (cond
          (and eb? ab?)
          (for [val (get-in idx [:eav re ra])] [re ra val])

          (and ab? vb?)
          (for [eid (get-in idx [:ave ra rv])] [eid ra rv])

          ab?
          (for [[eid vs] (get-in idx [:aev ra])
                val vs]
            [eid ra val])

          eb?
          (for [[attr vs] (get-in idx [:eav re])
                val vs]
            [re attr val])

          :else
          (for [[eid amap] (:eav idx)
                [attr vs] amap
                val vs]
            [eid attr val]))]
    (keep (fn [[e a v]]
            (when-let [e1 (bind-pattern-slot env pe e)]
              (when-let [e2 (bind-pattern-slot e1 pa a)]
                (bind-pattern-slot e2 pv v))))
          candidates)))

(def ^:private pred-fns
  "Allowed pure functions/predicates inside `[(fn args...)]` Datalog clauses."
  {'=                       =
   'not=                    not=
   '<                       <
   '<=                      <=
   '>                       >
   '>=                      >=
   '+                       +
   '-                       -
   '*                       *
   'inc                     inc
   'dec                     dec
   'count                   count
   'str                     str
   'name                    name
   'keyword                 keyword
   'nil?                    nil?
   'some?                   some?
   'string?                 string?
   'number?                 number?
   'boolean?                boolean?
   'vector?                 vector?
   'map?                    map?
   'contains?               contains?
   'get                     get
   're-find                 re-find
   're-matches              re-matches
   'str/starts-with?        str/starts-with?
   'str/ends-with?          str/ends-with?
   'str/includes?           str/includes?
   'str/lower-case          str/lower-case
   'str/upper-case          str/upper-case
   'subs                    subs
   'clojure.string/starts-with? str/starts-with?
   'clojure.string/ends-with?   str/ends-with?
   'clojure.string/includes?    str/includes?})

(defn- index-from-datoms
  "Extracts `{child #{parent}}` from indexed datoms `idx` over `:prop/r` in
   `kimun.kernel.graph.hierarchy/subclass-relations`."
  [idx]
  (reduce (fn [m rname]
            (reduce (fn [m2 peid]
                      (let [ae (first (get-in idx [:eav peid :prop/a]))
                            be (first (get-in idx [:eav peid :prop/b]))
                            a (first (get-in idx [:eav ae :term/name]))
                            b (first (get-in idx [:eav be :term/name]))]
                        (if (and a b)
                          (update m2 a (fnil conj #{}) b)
                          m2)))
                    m
                    (get-in idx [:ave :prop/r rname])))
          {}
          hierarchy/subclass-relations))

(defn ancestors-of
  "All `rdfs:subClassOf` / dotted ancestors of term `t` in kernel `db`, nearest
   first, cycle-safe."
  [db t]
  (hierarchy/ancestors (hierarchy/db-index db) t))

(defn subclass*
  "True when `sub` is `sup` or descends from `sup` by `rdfs:subClassOf` or dotted
   names in `db` (reflexive-transitive closure without calling Python)."
  [db sub sup]
  (hierarchy/descends? (hierarchy/db-index db) sup false sub))

(defn- subclass-tuples
  "Computes all `[sub sup]` pairs reachable in `idx` via `hierarchy/descends?`."
  [idx]
  (let [hidx (index-from-datoms idx)
        all-terms (into (set (keys (get-in idx [:ave :term/name])))
                        (apply concat (keys hidx) (vals hidx)))]
    (into #{}
          (for [t all-terms
                sup (cons t (hierarchy/ancestors hidx t))]
            [t sup]))))

(defn- eval-pred-clause
  "Evaluates `[(op a1 ...)]` or `[(op a1 ...) ?out]` against `env`."
  [idx env clause]
  (let [call-form (first clause)
        binding-target (when (= 2 (count clause)) (second clause))]
    (when-not (and (seq? call-form) (symbol? (first call-form)))
      (err/raise :datalog/invalid-clause
                 (str "invalid predicate clause: " (pr-str clause))
                 {:clause clause}))
    (let [op (first call-form)
          f (cond
              (= op 'subclass*) (let [hidx (index-from-datoms idx)]
                                  (fn [sub sup] (hierarchy/descends? hidx sup false sub)))
              (= op 'types/matches-term?) (let [hidx (index-from-datoms idx)]
                                            (fn [target exact? t] (hierarchy/descends? hidx target (boolean exact?) t)))
              :else (get pred-fns op))]
      (when-not f
        (err/raise :datalog/unknown-predicate
                   (str "unsupported predicate in Datalog query: " op)
                   {:op op :clause clause}))
      (let [args (mapv (fn [a]
                         (cond
                           (qvar? a) (if (contains? env a)
                                        (get env a)
                                        (err/raise :datalog/unbound-var
                                                   (str "unbound variable `" a "` in predicate " (pr-str clause))
                                                   {:var a :clause clause}))
                           :else a))
                       (rest call-form))
            res (apply f args)]
        (if binding-target
          (when (some? res)
            (when-let [env' (bind-pattern-slot env binding-target res)]
              [env']))
          (when res [env]))))))

(defn- parse-rules
  "Parses Datomic rule definitions `[[(rule-name ?x ?y) clause ...] ...]`
   into `{rule-name [{:params [...] :body [...]} ...]}`."
  [rule-forms]
  (reduce (fn [acc rform]
            (let [[head & body] rform
                  rname (first head)
                  params (vec (rest head))]
              (update acc rname (fnil conj []) {:params params :body (vec body)})))
          {}
          rule-forms))

(defn- parse-in-bindings
  "Binds `:in` parameters against `inputs`, returning `{:envs [env...] :rules rules-map}`."
  [in-specs inputs]
  (loop [specs in-specs
         ins inputs
         envs [{}]
         rules {}]
    (if-not (seq specs)
      {:envs envs :rules rules}
      (let [sp (first specs)]
        (cond
          (= '$ sp)
          (recur (rest specs) (rest ins) envs rules)

          (= '% sp)
          (let [r-arg (first ins)]
            (recur (rest specs) (rest ins) envs (merge rules (parse-rules r-arg))))

          (qvar? sp)
          (let [val (first ins)]
            (recur (rest specs) (rest ins)
                   (mapv #(assoc % sp val) envs)
                   rules))

          (and (vector? sp) (= 2 (count sp)) (= '... (second sp)) (qvar? (first sp)))
          (let [var (first sp)
                coll (first ins)]
            (recur (rest specs) (rest ins)
                   (vec (for [e envs v coll] (assoc e var v)))
                   rules))

          (vector? sp)
          (let [tup (first ins)]
            (recur (rest specs) (rest ins)
                   (mapv (fn [e]
                           (reduce (fn [acc [var val]]
                                     (if (or (wildcard? var) (nil? var)) acc (assoc acc var val)))
                                   e
                                   (map vector sp tup)))
                         envs)
                   rules))

          :else
          (err/raise :datalog/invalid-in
                     (str "unsupported :in parameter spec: " (pr-str sp))
                     {:spec sp}))))))

(declare eval-clauses)

(defn- rule-relation-tuples
  "Computes all derived tuples `#{[v1 v2 ...]}` for `rule-name` under `idx` and
   `rules` via bounded semi-naive fixpoint iteration."
  [idx rules rule-name]
  (let [defs (get rules rule-name)]
    (when-not (seq defs)
      (err/raise :datalog/unknown-rule (str "unknown Datalog rule: " rule-name) {:rule rule-name}))
    (loop [rel {rule-name #{}}
           iters 0]
      (when (> iters 256)
        (err/raise :datalog/rule-limit "rule fixpoint exceeded 256 iterations" {:rule rule-name}))
      (let [next-tuples
            (reduce
             (fn [acc {:keys [params body]}]
               (let [envs (eval-clauses idx rules rel [{}] body)]
                 (into acc
                       (keep (fn [env]
                               (when (every? #(or (not (qvar? %)) (contains? env %)) params)
                                 (mapv #(if (qvar? %) (get env %) %) params))))
                       envs)))
             (get rel rule-name)
             defs)]
        (if (= next-tuples (get rel rule-name))
          next-tuples
          (recur (assoc rel rule-name next-tuples) (inc iters)))))))

(defn- eval-rule-call
  "Matches rule invocation `(rule-name a1 a2 ...)` against derived rule tuples
   or the built-in `subclass*` relation."
  [idx rules rel-cache env clause]
  (let [rname (first clause)
        args (vec (rest clause))
        tuples (or (get rel-cache rname)
                   (when (and (= 'subclass* rname) (not (contains? rules 'subclass*)))
                     (subclass-tuples idx))
                   (rule-relation-tuples idx rules rname))]
    (keep (fn [tup]
            (when (= (count tup) (count args))
              (reduce (fn [acc [arg val]]
                        (when acc (bind-pattern-slot acc arg val)))
                      env
                      (map vector args tup))))
          tuples)))

(defn- eval-one-clause
  "Evaluates one `:where` clause over current `envs`."
  [idx rules rel-cache envs clause]
  (cond
    (vector? clause)
    (if (and (seq clause) (seq? (first clause)))
      (vec (mapcat #(eval-pred-clause idx % clause) envs))
      (vec (mapcat #(match-data-pattern idx % clause) envs)))

    (and (seq? clause) (= 'not (first clause)))
    (vec (filter (fn [env]
                   (empty? (eval-clauses idx rules rel-cache [env] (vec (rest clause)))))
                 envs))

    (and (seq? clause) (symbol? (first clause)))
    (vec (mapcat #(eval-rule-call idx rules rel-cache % clause) envs))

    :else
    (err/raise :datalog/invalid-clause
               (str "invalid :where clause: " (pr-str clause))
               {:clause clause})))

(defn- eval-clauses
  "Threads `envs` through a sequence of `:where` clauses."
  [idx rules rel-cache envs clauses]
  (reduce (fn [cur c]
            (if (empty? cur)
              (reduced [])
              (eval-one-clause idx rules rel-cache cur c)))
          envs
          clauses))

(defn db-indexes
  "Builds Datalog `:eav`, `:aev`, and `:ave` lookup indexes for kernel `db`."
  [db]
  (build-indexes (db->datoms db)))

(defn q-with-indexes
  "Evaluates a Datomic-style Datalog `query` against prebuilt `idx` and
   optional `:in` `inputs`."
  [idx query & inputs]
  (let [{:keys [find-mode find-vars in where]} (parse-query-form query)
        has-source? (some #(= '$ %) in)
        all-inputs (if has-source? (cons nil inputs) inputs)
        {:keys [envs rules]} (parse-in-bindings in all-inputs)
        results (eval-clauses idx rules {} envs where)
        project (fn [env] (mapv #(get env %) find-vars))]
    (case find-mode
      :rel (into #{} (map project) results)
      :coll (vec (distinct (map #(get % (first find-vars)) results)))
      :tuple (some-> (first results) project)
      :scalar (some-> (first results) (get (first find-vars))))))

(defn q
  "Evaluates a Datomic-style Datalog `query` against `datoms` (`[e a v]`) and
   optional `:in` `inputs`. Supports `:find` relation, collection `[?x ...]`,
   tuple `[?x ?y]`, scalar `?x .`, `:in` bindings including `%` rules, `(not ...)`,
   pure predicate expressions, and fixpoint recursive rules."
  [query datoms & inputs]
  (apply q-with-indexes (build-indexes datoms) query inputs))

(defn- resolve-eid
  "Resolves either a string `eid` or lookup ref `[:attr val]` using `idx`."
  [idx eid-or-ref]
  (if (and (vector? eid-or-ref) (= 2 (count eid-or-ref)))
    (let [[attr val] eid-or-ref]
      (first (sort (get-in idx [:ave attr val]))))
    eid-or-ref))

(defn pull-with-indexes
  "Extracts a map matching `pattern` (`[*]` or attribute vector) for entity ID or
   lookup ref `eid-or-ref` from prebuilt `idx`; returns nil when the entity has no datoms."
  [idx pattern eid-or-ref]
  (let [eid (resolve-eid idx eid-or-ref)
        attrs-map (when eid (get-in idx [:eav eid]))]
    (when (seq attrs-map)
      (let [wanted (if (or (= '[*] pattern) (some #(= '* %) pattern))
                     (sort (keys attrs-map))
                     pattern)]
        (into {}
              (keep (fn [attr]
                      (when-let [vs (get attrs-map attr)]
                        [attr (if (contains? many-attrs attr)
                                (vec (sort vs))
                                (first vs))])))
              wanted)))))

(defn pull
  "Extracts a map matching `pattern` (`[*]` or attribute vector) for entity ID or
   lookup ref `eid-or-ref` from `datoms`; returns nil when the entity has no datoms."
  [datoms pattern eid-or-ref]
  (pull-with-indexes (build-indexes datoms) pattern eid-or-ref))

(defn datalog-q
  "Runs a Datomic-style Datalog `query` against the pure Ring 0 projection of the
   kernel database `db` (`db->datoms`) with optional `:in` `inputs`."
  [db query & inputs]
  (apply q query (db->datoms db) inputs))

(defn db-pull
  "Runs Datomic-style `pull` for `pattern` and `eid-or-ref` over the kernel
   database `db` (`db->datoms`)."
  [db pattern eid-or-ref]
  (pull (db->datoms db) pattern eid-or-ref))

;; ---------------------------------------------------------------------------
;; Compact v3 Storage Projection, Lossless Hydration & Query Rewriter (Ring 0)
;; ---------------------------------------------------------------------------

(def compact-base-schema
  "Minimal Datalevin v3 schema for compact dual-plane persistence: omits
   redundant `:prop/edn`, `:entity/label`, `:prop/a-id`, `:prop/b-id`,
   `:term/ancestor`, and per-edge provenance strings, interning provenance
   under `:prov/id` and pairing with dynamic `:kimun.rel.*` direct datoms."
  {:entity/id          {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :entity/kind        {:db/valueType :db.type/keyword}
   :entity/types       {:db/valueType :db.type/string :db/cardinality :db.cardinality/many}
   :entity/edn         {:db/valueType :db.type/string}
   :term/name          {:db/valueType :db.type/string}
   :anchor/path        {:db/valueType :db.type/string}
   :anchor/locator-edn {:db/valueType :db.type/string}
   :files/pattern      {:db/valueType :db.type/string}
   :generated/path     {:db/valueType :db.type/string}
   :literal/lexical    {:db/valueType :db.type/string}
   :literal/datatype   {:db/valueType :db.type/string}
   :literal/lang       {:db/valueType :db.type/string}
   :prop/id            {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :prop/r             {:db/valueType :db.type/string}
   :prop/a             {:db/valueType :db.type/ref}
   :prop/b             {:db/valueType :db.type/ref}
   :prop/prov          {:db/valueType :db.type/ref}
   :prop/at-line       {:db/valueType :db.type/long}
   :prop/seq           {:db/valueType :db.type/long}
   :prop/extra-edn     {:db/valueType :db.type/string}
   :prov/id            {:db/valueType :db.type/string :db/unique :db.unique/identity}
   :prov/file          {:db/valueType :db.type/string}
   :prov/at-file       {:db/valueType :db.type/string}
   :prov/context       {:db/valueType :db.type/string}
   :prov/how           {:db/valueType :db.type/keyword}
   :prov/by            {:db/valueType :db.type/string}})

(def compact-pull-attrs
  "Entity attributes pulled when hydrating reified propositions from Datalevin v3."
  [:entity/id :entity/kind :entity/edn :term/name :anchor/path :anchor/locator-edn
   :files/pattern :generated/path :literal/lexical :literal/datatype :literal/lang :prop/id])

(defn encode-rel-attr
  "Bijectively encodes relation name `rel-name` into a valid keyword in
   `kimun.rel.ref` (`:ref`) or `kimun.rel.str` (`:str`)."
  [kind rel-name]
  (let [ns-str (case kind
                 :ref "kimun.rel.ref"
                 :str "kimun.rel.str"
                 (err/raise :datalog/invalid-rel-kind
                            (str "unknown direct rel kind: " (pr-str kind))
                            {:kind kind :relation rel-name}))
        s (str rel-name)
        sb (StringBuilder.)]
    (dotimes [i (.length s)]
      (let [ch (.charAt s i)
            code (int ch)]
        (if (or (and (>= code (int \a)) (<= code (int \z)))
                (and (>= code (int \A)) (<= code (int \Z)))
                (and (>= code (int \0)) (<= code (int \9)))
                (= ch \.)
                (= ch \-))
          (.append sb ch)
          (.append sb (str "_" (Integer/toHexString code) "_")))))
    (let [local (let [res (str sb)]
                  (if (or (str/blank? res) (= \. (.charAt res 0)) (= \- (.charAt res 0)))
                    (str "r" res)
                    res))]
      (keyword ns-str local))))

(defn direct-observable?
  "True when proposition `p` carries no per-proposition history/notes and can be
   stored as a direct datom under its originating file manifest."
  [p]
  (and (= :observed (:how p))
       (not (contains? p :replaces))
       (not (contains? p :reason))
       (not (contains? p :why))
       (not (contains? p :fingerprint))
       (not (contains? p :probability))
       (not (contains? p :also-at))
       (not (contains? p :rev))
       (<= (count (:sources p)) 1)
       (not= :proposition (types/node-kind (:a p)))
       (not= :proposition (types/node-kind (:b p)))))

(defn plain-string-node?
  "True when object node `b` is an untyped plain string eligible for `:kimun.rel.str/*`."
  [b]
  (string? b))

(defn- node-entity-compact-map
  "Builds a minimal entity map without `:entity/label` or `:term/ancestor` for
   compact Datalevin v3 persistence, attaching `:entity/edn` only when needed for
   lossless reconstruction."
  [node bound-types]
  (let [eid (node-entity-id node)
        kind (types/node-kind node)
        base (cond-> {:entity/id eid :entity/kind kind}
               (seq bound-types) (assoc :entity/types (vec (sort bound-types))))
        extra
        (case kind
          :term
          (if (or (:iri node) (not= #{:term} (set (keys node))))
            {:term/name (:term node) :entity/edn (pr-str node)}
            {:term/name (:term node)})

          :anchor
          (let [a (:anchor node)
                {:keys [path locator]} a]
            (if (not (every? #{:path :locator} (keys a)))
              {:anchor/path path :entity/edn (pr-str node)}
              (cond-> {:anchor/path path}
                (contains? a :locator) (assoc :anchor/locator-edn (pr-str locator)))))

          :files
          (if (= #{:files} (set (keys node)))
            {:files/pattern (:files node)}
            {:entity/edn (pr-str node)})

          :generated
          (if (= #{:generated} (set (keys node)))
            {:generated/path (get-in node [:generated :path])}
            {:entity/edn (pr-str node)})

          :proposition
          {:prop/id (:proposition node)}

          :literal
          (if (and (map? node)
                   (contains? node :literal)
                   (every? #{:literal :datatype :lang} (keys node)))
            (clean-map {:literal/lexical (:literal node)
                        :literal/datatype (:datatype node)
                        :literal/lang (:lang node)})
            {:entity/edn (pr-str node)})

          {:entity/edn (pr-str node)})]
    (merge base extra)))

(defn- entity-map->node
  "Losslessly reconstructs a canonical Ring 0 node map/scalar from a pulled compact
   Datalevin entity map."
  [m]
  (cond
    (nil? m) nil
    (contains? m :entity/edn) (edn/read-string (:entity/edn m))
    :else
    (case (:entity/kind m)
      :term {:term (:term/name m)}
      :anchor (let [a (cond-> {:path (:anchor/path m)}
                        (contains? m :anchor/locator-edn)
                        (assoc :locator (edn/read-string (:anchor/locator-edn m))))]
                {:anchor a})
      :files {:files (:files/pattern m)}
      :generated {:generated {:path (:generated/path m)}}
      :proposition {:proposition (:prop/id m)}
      :literal (clean-map {:literal (:literal/lexical m)
                           :datatype (:literal/datatype m)
                           :lang (:literal/lang m)})
      nil)))

(defn db->compact-storage
  "Projects immutable `db` into compact v3 storage structures:
   `{:schema :tx-data :meta-kv :files-kv :direct-rels :reified-rels}`.
   Simple `:observed` propositions become direct datoms + per-file manifests in
   `:files-kv`; remaining propositions are reified with interned `:prov/id`."
  ([db] (db->compact-storage nil db {}))
  ([host db] (db->compact-storage host db {}))
  ([_host db {:keys [seq-offset] :or {seq-offset 0}}]
   (let [seq-base (long seq-offset)
         by-eid (bindings-by-eid db)
         declared-prop-ids (into #{} (map (fn [p] (str "prop:" (:id p)))) (:propositions db))
         indexed-props (map-indexed (fn [idx p] [(+ seq-base (long idx)) p]) (:propositions db))
         direct-items (filter (comp direct-observable? second) indexed-props)
         reified-items (remove (comp direct-observable? second) indexed-props)
         direct-rels (reduce (fn [m [_ p]]
                               (let [k (if (plain-string-node? (:b p)) :str :ref)]
                                 (update m (:r p) (fnil conj #{}) k)))
                             {}
                             direct-items)
         reified-rels (into #{} (map (comp :r second)) reified-items)
         dyn-schema (reduce-kv (fn [s r kinds]
                                 (cond-> s
                                   (contains? kinds :ref)
                                   (assoc (encode-rel-attr :ref r) {:db/valueType :db.type/ref :db/cardinality :db.cardinality/many})
                                   (contains? kinds :str)
                                   (assoc (encode-rel-attr :str r) {:db/valueType :db.type/string :db/cardinality :db.cardinality/many})))
                               {}
                               direct-rels)
         ;; Track entities needed in Datalog (all endpoints of direct/reified/bindings)
         all-ref-nodes (reduce (fn [acc [_ p]]
                                 (let [a (:a p)
                                       b (:b p)
                                       aid (node-entity-id a)
                                       bid (node-entity-id b)]
                                   (cond-> acc
                                     (not (contains? declared-prop-ids aid)) (assoc aid a)
                                     (and (not (direct-observable? p)) (not (contains? declared-prop-ids bid))) (assoc bid b)
                                     (and (direct-observable? p) (not (plain-string-node? b))) (assoc bid b))))
                               (into {}
                                     (for [{:keys [target]} (vals (:type-bindings db))
                                           :let [eid (node-entity-id target)]
                                           :when (not (contains? declared-prop-ids eid))]
                                       [eid target]))
                               indexed-props)
         referenced-prop-eids (into #{}
                                    (concat
                                     (keep (fn [[_ p]]
                                             (let [aid (node-entity-id (:a p))]
                                               (when (contains? declared-prop-ids aid) aid)))
                                           reified-items)
                                     (keep (fn [[_ p]]
                                             (let [bid (node-entity-id (:b p))]
                                               (when (contains? declared-prop-ids bid) bid)))
                                           reified-items)
                                     (keep (fn [{:keys [target]}]
                                             (let [eid (node-entity-id target)]
                                               (when (contains? declared-prop-ids eid) eid)))
                                           (vals (:type-bindings db)))))
         direct-by-subj (reduce (fn [m [_ p]]
                                  (let [aid (node-entity-id (:a p))
                                        b (:b p)
                                        attr (encode-rel-attr (if (plain-string-node? b) :str :ref) (:r p))
                                        val (if (plain-string-node? b) b [:entity/id (node-entity-id b)])]
                                    (update-in m [aid attr] (fnil conj []) val)))
                                {}
                                direct-items)
         entity-base-tx (mapv (fn [eid]
                                (node-entity-compact-map (get all-ref-nodes eid) (get by-eid eid)))
                              (sort (keys all-ref-nodes)))
         direct-slot-tx (mapv (fn [eid]
                                (reduce-kv (fn [em attr vs] (assoc em attr (vec (distinct vs))))
                                           {:entity/id eid}
                                           (get direct-by-subj eid)))
                              (sort (keys direct-by-subj)))
         prov-key-fn (fn [p]
                       {:file (get-in p [:source :path])
                        :at-file (get-in p [:at :file])
                        :context (:context p)
                        :how (:how p)
                        :by (:by p)})
         prov-id-fn (fn [pk]
                      (canon/digest _host pk))
         prov-maps (into {}
                         (map (fn [[_ p]]
                                (let [pk (prov-key-fn p)
                                      pid (prov-id-fn pk)]
                                  [pid (clean-map {:prov/id pid
                                                   :prov/file (:file pk)
                                                   :prov/at-file (:at-file pk)
                                                   :prov/context (:context pk)
                                                   :prov/how (:how pk)
                                                   :prov/by (:by pk)})])))
                         reified-items)
         prov-tx (mapv #(get prov-maps %) (sort (keys prov-maps)))
         reified-tx (mapv (fn [[seq-n p]]
                            (let [pid-str (:id p)
                                  eid (str "prop:" pid-str)
                                  pk (prov-key-fn p)
                                  pid (prov-id-fn pk)
                                  line (get-in p [:at :line])
                                  extra (cond-> (select-keys p [:why :fingerprint :reason :replaces :probability :rev :also-at])
                                          (not= (:source p) (when (:file pk) {:path (:file pk)}))
                                          (cond-> (contains? p :source) (assoc :source (:source p)))
                                          (or (> (count (:sources p)) 1)
                                              (and (contains? p :sources) (not= (:sources p) [{:path (:file pk)}]))
                                              (and (not (contains? p :sources)) (some? (:file pk))))
                                          (cond-> (contains? p :sources) (assoc :sources (:sources p))
                                                  (not (contains? p :sources)) (assoc :no-sources? true))
                                          (and (some? (:at p))
                                               (or (not (integer? line))
                                                   (not= (:at p) {:file (:at-file pk) :line line})))
                                          (assoc :at-raw (:at p)))
                                  aid (node-entity-id (:a p))
                                  bid (node-entity-id (:b p))]
                              (clean-map (cond-> {:prop/id pid-str
                                                  :prop/r (:r p)
                                                  :prop/a [:entity/id aid]
                                                  :prop/b [:entity/id bid]
                                                  :prop/prov [:prov/id pid]
                                                  :prop/at-line (when (integer? line) (long line))
                                                  :prop/seq seq-n
                                                  :prop/extra-edn (when (seq extra) (pr-str extra))}
                                           (contains? referenced-prop-eids eid)
                                           (assoc :entity/id eid
                                                  :entity/kind :proposition
                                                  :entity/types (vec (sort (get by-eid eid))))))))
                          reified-items)
         files-kv (reduce (fn [m [seq-n p]]
                            (let [f (or (db/prop-source-file p) "")
                                  grp-key {:ctx (:context p)
                                           :by (:by p)
                                           :at (:at p)
                                           :src-kind (cond
                                                       (and (contains? p :source) (contains? p :sources)) :both
                                                       (contains? p :source) :source-only
                                                       (contains? p :sources) :sources-only
                                                       :else :none)}]
                              (update-in m [f grp-key] (fnil conj []) [seq-n (:r p) (:a p) (:b p)])))
                          {}
                          direct-items)
         files-kv' (into {}
                         (for [[f grp-map] files-kv]
                           [f {:groups (mapv (fn [[gk facts]] (assoc gk :facts facts)) grp-map)
                               :direct-datoms (vec
                                               (distinct
                                                (for [[_ r a b] (mapcat val grp-map)]
                                                  [(node-entity-id a)
                                                   (encode-rel-attr (if (plain-string-node? b) :str :ref) r)
                                                   (if (plain-string-node? b) b [:entity/id (node-entity-id b)])])))}]))
         meta-kv (cond-> {:relations (:relations db)
                          :types (:types db)
                          :type-bindings (:type-bindings db)
                          :views (:views db)
                          :projections (:projections db)
                          :plugins (:plugins db)
                          :commands (:commands db)
                          :direct-rels direct-rels
                          :reified-rels reified-rels}
                   (seq (:hooks db)) (assoc :hooks (:hooks db))
                   (seq (:contexts db)) (assoc :contexts (:contexts db))
                   (some? (:store-namespace db)) (assoc :store-namespace (:store-namespace db))
                   (seq (:store-links db)) (assoc :store-links (:store-links db)))]
     {:schema dyn-schema
      :tx-data (vec (concat entity-base-tx direct-slot-tx prov-tx reified-tx))
      :meta-kv meta-kv
      :files-kv files-kv'
      :direct-rels direct-rels
      :reified-rels reified-rels})))

(defn compact-storage->db
  "Losslessly hydrates a canonical Ring 0 `db` map from compact v3 `:meta-kv`,
   per-file KV entries `files-kv`, and pulled Datalevin reified proposition maps."
  [host meta-kv files-kv reified-prop-maps]
  (let [direct-seq-props
        (for [[src-file {:keys [groups]}] files-kv
              {:keys [ctx by at src-kind facts]} groups
              [seq-n r a b] facts]
          (let [id (canon/digest host {:r r :a a :b b :context ctx})
                f-src (when-not (str/blank? src-file) {:path src-file})
                base (cond-> {:r r :a a :b b :context ctx :at at :id id :how :observed :by by}
                       (and f-src (or (= :both src-kind) (= :source-only src-kind)))
                       (assoc :source f-src)
                       (and f-src (or (= :both src-kind) (= :sources-only src-kind)))
                       (assoc :sources [f-src]))]
            [seq-n base]))
        reified-seq-props
        (for [m reified-prop-maps
              :let [pv (:prop/prov m)
                    extra (when-let [s (:prop/extra-edn m)] (edn/read-string s))
                    f (:prov/file pv)
                    at-file (:prov/at-file pv)
                    at-line (:prop/at-line m)
                    at-val (cond
                             (contains? extra :at-raw) (:at-raw extra)
                             (or at-file at-line) (clean-map {:file at-file :line at-line})
                             :else nil)
                    base {:r (:prop/r m)
                          :a (entity-map->node (:prop/a m))
                          :b (entity-map->node (:prop/b m))
                          :context (:prov/context pv)
                          :at at-val
                          :id (:prop/id m)
                          :how (:prov/how pv)
                          :by (:prov/by pv)}
                    notes (dissoc (or extra {}) :at-raw :no-sources?)
                    with-notes (merge base notes)
                    with-src (cond-> with-notes
                               (and f (not (contains? notes :source)) (not (contains? notes :sources)))
                               (cond-> true (assoc :source {:path f})
                                       (not (:no-sources? extra)) (assoc :sources [{:path f}])))]]
          [(or (:prop/seq m) Long/MAX_VALUE) with-src])
        raw-props (->> (concat direct-seq-props reified-seq-props)
                       (sort-by (juxt first (comp :id second)))
                       (mapv second))
        prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) raw-props)
        base {:relations (or (:relations meta-kv) {})
              :propositions raw-props
              :prop-index prop-index
              :types (or (:types meta-kv) {})
              :type-bindings (or (:type-bindings meta-kv) {})
              :views (or (:views meta-kv) {})
              :projections (or (:projections meta-kv) {})
              :plugins (or (:plugins meta-kv) {})
              :commands (or (:commands meta-kv) {})}]
    (cond-> base
      (seq (:hooks meta-kv)) (assoc :hooks (:hooks meta-kv))
      (seq (:contexts meta-kv)) (assoc :contexts (:contexts meta-kv))
      (some? (:store-namespace meta-kv)) (assoc :store-namespace (:store-namespace meta-kv))
      (seq (:store-links meta-kv)) (assoc :store-links (:store-links meta-kv)))))

(def ^:private hydrated-only-attrs
  "Attributes only materialized on hydrated Ring 0 `db`, never in compact v3 LMDB."
  #{:entity/label :term/ancestor :proposition/how :proposition/by :prop/id :prop/seq
    :prop/source-file :prop/at-file :prop/context :prop/edn
    :rel/name :rel/local :rel/context :rel/doc :rel/edn
    :type/name :type/kind :type/spec-edn :type/edn
    :binding/key :binding/edn :view/name :view/edn
    :projection/name :projection/edn :context/name :context/edn
    :plugin/name :plugin/doc :plugin/spec-edn :plugin/edn
    :command/key :command/plugin :command/name :command/doc :command/spec-edn :command/edn
    :hook/name :hook/spec-edn :hook/edn :meta/key :meta/edn
    :activity/id :activity/actor :activity/at :activity/edn})

(defn- query->map
  "Normalizes vector or map Datalog `query` into `{:vec? bool :map m}`."
  [query]
  (if (map? query)
    {:vec? false :map query}
    (loop [xs query cur nil acc {}]
      (if-not (seq xs)
        {:vec? true :map acc}
        (let [x (first xs)]
          (if (keyword? x)
            (recur (rest xs) x (assoc acc x []))
            (recur (rest xs) cur (update acc cur (fnil conj []) x))))))))

(defn- map->query-vec
  "Rebuilds vector-form Datalog query from parsed map sections."
  [m]
  (let [order [:find :keys :strs :syms :in :where]
        ks (concat (filter #(contains? m %) order)
                   (remove (set order) (keys m)))]
    (vec (mapcat (fn [k] (cons k (get m k))) ks))))

(defn- flatten-find-vars
  "Collects all query variable symbols appearing inside `:find` forms."
  [find-forms]
  (into #{} (filter qvar?) (tree-seq coll? seq find-forms)))

(defn rewrite-query-for-compact
  "Inspects Datalog `query` against `direct-rels` (`{r #{:ref|:str}}`) and
   `reified-rels` (`#{r...}`), returning either `{:mode :datalevin :query q}`
   (when executable directly against compact v3 LMDB) or `{:mode :hydrated}`."
  [query direct-rels reified-rels]
  (try
    (let [{:keys [vec? map]} (query->map query)
          where (vec (or (:where map) []))
          in-list (vec (or (:in map) []))
          has-rules? (some #(= '% %) in-list)
          used-attrs (into #{}
                           (keep (fn [form]
                                   (when (and (vector? form) (keyword? (second form)))
                                     (second form))))
                           (tree-seq list? seq where))]
      (cond
        has-rules? {:mode :hydrated}
        (some hydrated-only-attrs used-attrs) {:mode :hydrated}
        (some #(not (vector? %)) where) {:mode :hydrated}
        :else
        (let [find-vars (flatten-find-vars (:find map))
              prop-clauses (filter #(contains? #{:prop/r :prop/a :prop/b :prop/a-id :prop/b-id} (second %)) where)
              pvars (into #{} (map first) prop-clauses)]
          (if (or (some #(not (qvar? %)) pvars)
                  (some find-vars pvars))
            {:mode :hydrated}
            (let [by-p (group-by first prop-clauses)
                  other-clauses (remove #(contains? #{:prop/r :prop/a :prop/b :prop/a-id :prop/b-id} (second %)) where)
                  other-vars (into #{} (filter qvar?) (tree-seq coll? seq other-clauses))
                  other-clauses-use-p? (some other-vars pvars)]
              (if other-clauses-use-p?
                {:mode :hydrated}
                (let [cnt (atom 0)
                      fresh-v (fn [pfx] (symbol (str "?__cmp_" pfx "_" (swap! cnt inc))))
                      id-ent-vars (atom {})
                      ent-var-for (fn [x]
                                    (if (qvar? x)
                                      (or (get @id-ent-vars x)
                                          (let [ev (fresh-v "e")]
                                            (swap! id-ent-vars assoc x ev)
                                            ev))
                                      (fresh-v "e")))
                      res (reduce
                           (fn [acc pv]
                             (if (= :hydrated (:mode acc))
                               (reduced acc)
                               (let [cs (get by-p pv)
                                     r-cs (filter #(= :prop/r (second %)) cs)
                                     r-val (when (= 1 (count r-cs)) (nth (first r-cs) 2 nil))]
                                 (if-not (string? r-val)
                                   (reduced {:mode :hydrated})
                                   (let [d-kinds (get direct-rels r-val)
                                         in-direct? (boolean (seq d-kinds))
                                         in-reified? (contains? reified-rels r-val)]
                                     (cond
                                       ;; Unobserved/non-existent relation: keep [?p :prop/r r-val] + other attrs -> empty fast
                                       (and (not in-direct?) (not in-reified?))
                                       (let [extra (atom [])
                                             mapped (mapv (fn [[_ a v]]
                                                            (case a
                                                              :prop/a-id (let [ev (ent-var-for v)]
                                                                           (swap! extra conj [ev :entity/id v])
                                                                           [pv :prop/a ev])
                                                              :prop/b-id (let [ev (ent-var-for v)]
                                                                           (swap! extra conj [ev :entity/id v])
                                                                           [pv :prop/b ev])
                                                              [pv a v]))
                                                          cs)]
                                         (update acc :clauses into (concat mapped @extra)))

                                       ;; Exclusively reified
                                       (and in-reified? (not in-direct?))
                                       (let [extra (atom [])
                                             mapped (mapv (fn [[_ a v]]
                                                            (case a
                                                              :prop/a-id (let [ev (ent-var-for v)]
                                                                           (swap! extra conj [ev :entity/id v])
                                                                           [pv :prop/a ev])
                                                              :prop/b-id (let [ev (ent-var-for v)]
                                                                           (swap! extra conj [ev :entity/id v])
                                                                           [pv :prop/b ev])
                                                              [pv a v]))
                                                          cs)]
                                         (update acc :clauses into (concat mapped @extra)))

                                       ;; Exclusively direct :ref
                                       (and (= #{:ref} d-kinds) (not in-reified?))
                                       (let [a-cs (filter #(= :prop/a (second %)) cs)
                                             aid-cs (filter #(= :prop/a-id (second %)) cs)
                                             b-cs (filter #(= :prop/b (second %)) cs)
                                             bid-cs (filter #(= :prop/b-id (second %)) cs)
                                             ae (cond
                                                  (seq a-cs) (nth (first a-cs) 2)
                                                  (seq aid-cs) (ent-var-for (nth (first aid-cs) 2))
                                                  :else (fresh-v "a"))
                                             be (cond
                                                  (seq b-cs) (nth (first b-cs) 2)
                                                  (seq bid-cs) (ent-var-for (nth (first bid-cs) 2))
                                                  :else (fresh-v "b"))
                                             rel-attr (encode-rel-attr :ref r-val)
                                             new-cs (cond-> [[ae rel-attr be]]
                                                      (seq aid-cs) (into (for [[_ _ v] aid-cs] [ae :entity/id v]))
                                                      (seq a-cs)   (into (for [[_ _ v] (rest a-cs)] [v :entity/id (fresh-v "dup")] ))
                                                      (seq bid-cs) (into (for [[_ _ v] bid-cs] [be :entity/id v])))]
                                         (if (> (+ (count a-cs) (count aid-cs)) 1)
                                           (reduced {:mode :hydrated})
                                           (if (> (+ (count b-cs) (count bid-cs)) 1)
                                             (reduced {:mode :hydrated})
                                             (update acc :clauses into new-cs))))

                                       :else
                                       (reduced {:mode :hydrated})))))))
                           {:mode :datalevin :clauses (vec other-clauses)}
                           (sort-by str pvars))]
                  (if (= :hydrated (:mode res))
                    {:mode :hydrated}
                    (let [new-map (assoc map :where (vec (distinct (:clauses res))))]
                      {:mode :datalevin
                       :query (if vec? (map->query-vec new-map) new-map)})))))))))
    (catch Exception _
      {:mode :hydrated})))
