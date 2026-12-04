(ns kimun.kernel.query.datalog
  "Pure Ring 0 Datomic-style schema, transaction/datom projection, Datalog query
   evaluator, and entity pull engine over `kimun.kernel.graph.db`. Maps normalized
   Kimun entities, propositions, relations, universal types, plugins,
   commands and hooks onto a canonical Datomic attribute model compatible with
   `kimun.kernel.ports.datalevin`."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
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

(defn- build-indexes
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

(defn q
  "Evaluates a Datomic-style Datalog `query` against `datoms` (`[e a v]`) and
   optional `:in` `inputs`. Supports `:find` relation, collection `[?x ...]`,
   tuple `[?x ?y]`, scalar `?x .`, `:in` bindings including `%` rules, `(not ...)`,
   pure predicate expressions, and fixpoint recursive rules."
  [query datoms & inputs]
  (let [{:keys [find-mode find-vars in where]} (parse-query-form query)
        idx (build-indexes datoms)
        has-source? (some #(= '$ %) in)
        all-inputs (if has-source? (cons datoms inputs) inputs)
        {:keys [envs rules]} (parse-in-bindings in all-inputs)
        results (eval-clauses idx rules {} envs where)
        project (fn [env] (mapv #(get env %) find-vars))]
    (case find-mode
      :rel (into #{} (map project) results)
      :coll (vec (distinct (map #(get % (first find-vars)) results)))
      :tuple (some-> (first results) project)
      :scalar (some-> (first results) (get (first find-vars))))))

(defn- resolve-eid
  "Resolves either a string `eid` or lookup ref `[:attr val]` using `idx`."
  [idx eid-or-ref]
  (if (and (vector? eid-or-ref) (= 2 (count eid-or-ref)))
    (let [[attr val] eid-or-ref]
      (first (sort (get-in idx [:ave attr val]))))
    eid-or-ref))

(defn pull
  "Extracts a map matching `pattern` (`[*]` or attribute vector) for entity ID or
   lookup ref `eid-or-ref` from `datoms`; returns nil when the entity has no datoms."
  [datoms pattern eid-or-ref]
  (let [idx (build-indexes datoms)
        eid (resolve-eid idx eid-or-ref)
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
