(ns kimun.query.datalog
  "Pure Ring 0 Datomic-style schema, transaction/datom projection, Datalog query
   evaluator, and entity pull engine over `kimun.kernel.graph.db`. Maps normalized
   Kimun entities, propositions, relations, universal types, plugins,
   commands and hooks onto a canonical Datomic attribute model."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.host.interface :as host]
            [kimun.base.interface.err :as err]
            [kimun.base.interface.ref :as ref]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.graph.interface.types :as types]))

(def supported-in-memory-subset
  "Frozen minimal in-memory Datalog subset guaranteed by `datalog-q` for
   `support`, `action`, and `session` (`D7`, `T11`). Queries beyond this subset
   are not supported."
  {:find-forms #{:rel :scalar :coll}
   :in-forms #{:$ :subject}
   :clauses #{:pattern :or :not :predicate :binding}
   :proposition-attrs #{:prop/r :prop/a :prop/b :prop/context :prop/how :prop/by}
   :backend-of-record :database})

(def kimun-schema
  "Canonical Datomic-style schema for Kimun governed knowledge graphs. A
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
   exceeds 200 bytes, so ids stay short."
  [prefix s]
  (let [bs (host/utf8-bytes (str s))]
    (if (<= (alength bs) 200)
      s
      (str prefix "sha256:" (host/sha256-hex bs)))))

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
  "Drops entries whose values are `nil` or empty collections so tx-data never
   contains nil attributes."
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

(defn- prop-tx-map
  "Builds the Datomic entity attribute map for proposition `p` at `seq-num`
   with optional `:entity/types` lookup map `by-eid`."
  [by-eid seq-num {:keys [id r a b context at how by] :as p}]
  (let [eid (str "prop:" id)
        aid (node-entity-id a)
        bid (node-entity-id b)
        src-file (db/prop-source-file p)]
    (clean-map {:entity/id eid
                :entity/kind :proposition
                :entity/label (str "(" r " " aid " " bid ")")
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
                :prop/seq (long seq-num)
                :prop/edn (pr-str p)
                :proposition/how how
                :proposition/by by})))

(defn- rel-tx-map
  "Builds the Datomic tx map for relation entry `r` named `qname`."
  [qname r]
  (clean-map {:rel/name qname
              :rel/local (:name r)
              :rel/context (:context r)
              :rel/doc (:doc r)
              :rel/edn (pr-str r)}))

(defn- type-tx-map
  "Builds the Datomic tx map for universal type entry `t` named `tname`."
  [tname t]
  (clean-map {:type/name tname
              :type/kind (get-in t [:spec :kind])
              :type/spec-edn (pr-str (:spec t))
              :type/edn (pr-str t)}))

(defn- binding-tx-map
  "Builds the Datomic tx map for type-binding `[target tname]` -> `entry`."
  [[target tname] entry]
  {:binding/key (cap-entity-id "bind:" (str (node-entity-id target) "|" tname))
   :binding/edn (pr-str {:key [target tname] :entry entry})})

(defn- plugin-tx-map
  "Builds the Datomic tx map for plugin entry `pl` named `pname`."
  [pname pl]
  (clean-map {:plugin/name pname
              :plugin/doc (get-in pl [:spec :doc])
              :plugin/spec-edn (pr-str (:spec pl))
              :plugin/edn (pr-str pl)}))

(defn- cmd-tx-map
  "Builds the Datomic tx map for command entry `c` keyed by `ckey`."
  [ckey c]
  (clean-map {:command/key ckey
              :command/plugin (:plugin c)
              :command/name (:name c)
              :command/doc (get-in c [:spec :doc])
              :command/spec-edn (pr-str (:spec c))
              :command/edn (pr-str c)}))

(defn- hook-tx-map
  "Builds the Datomic tx map for hook entry `h` named `hname`."
  [hname h]
  {:hook/name hname
   :hook/spec-edn (pr-str (assoc (:spec h) :doc (:doc h)))
   :hook/edn (pr-str h)})

(defn db->tx-data
  "Projects immutable `db` into a vector of Datomic-style transaction maps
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
         rel-tx (mapv #(rel-tx-map % (get-in db [:relations %])) (sort (keys (:relations db))))
         type-tx (mapv #(type-tx-map % (get-in db [:types %])) (sort (keys (:types db))))
         binding-tx (mapv #(binding-tx-map % (get-in db [:type-bindings %]))
                          (sort-by #(vector (node-entity-id (first %)) (second %))
                                   (keys (:type-bindings db))))
         view-tx (mapv (fn [vname]
                         {:view/name vname
                          :view/edn (pr-str (get-in db [:views vname]))})
                       (sort (keys (:views db))))
         proj-tx (mapv (fn [pname]
                         {:projection/name pname
                          :projection/edn (pr-str (get-in db [:projections pname]))})
                       (sort (keys (:projections db))))
         ctx-tx (mapv (fn [cname]
                        {:context/name cname
                         :context/edn (pr-str (get-in db [:contexts cname]))})
                      (sort (keys (:contexts db))))
         plugin-tx (mapv #(plugin-tx-map % (get-in db [:plugins %])) (sort (keys (:plugins db))))
         cmd-tx (mapv #(cmd-tx-map % (get-in db [:commands %])) (sort (keys (:commands db))))
         hook-tx (mapv #(hook-tx-map % (get-in db [:hooks %])) (sort (keys (:hooks db))))
         meta-tx (cond-> []
                   (:store-namespace db)
                   (conj {:meta/key "kimun:store-namespace"
                          :meta/edn (pr-str (:store-namespace db))})
                   (seq (:store-links db))
                   (conj {:meta/key "kimun:store-links"
                          :meta/edn (pr-str (:store-links db))}))
         prop-tx (vec (map-indexed
                       (fn [idx p] (prop-tx-map by-eid (+ seq-base (long idx)) p))
                       (:propositions db)))]
     (vec (concat entity-tx rel-tx type-tx binding-tx view-tx proj-tx ctx-tx plugin-tx cmd-tx hook-tx meta-tx prop-tx)))))

(defn tx-maps->db
  "Losslessly hydrates a pure canonical Ring 0 kernel `db` map from a sequence
   of `db->tx-data` entity maps."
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
                (some->> (:rel/name m) (str "rel:"))
                (some->> (:type/name m) (str "type:"))
                (:binding/key m)
                (some->> (:view/name m) (str "view:"))
                (some->> (:projection/name m) (str "proj:"))
                (some->> (:context/name m) (str "ctx:"))
                (some->> (:plugin/name m) (str "plugin:"))
                (some->> (:command/key m) (str "cmd:"))
                (some->> (:hook/name m) (str "hook:"))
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

(defn add-datoms-to-indexes
  "Adds a sequence of `[e a v]` `datoms` into Datalog indexes `idx` (`{:eav :aev :ave}`)."
  [idx datoms]
  (reduce (fn [acc [e a v]]
            (-> acc
                (update-in [:eav e a] (fnil conj #{}) v)
                (update-in [:aev a e] (fnil conj #{}) v)
                (update-in [:ave a v] (fnil conj #{}) e)))
          (or idx {:eav {} :aev {} :ave {}})
          datoms))

(defn- dissoc-index-entry
  "Removes `val` from the set at `[k1 k2]` inside two-level index map `m`,
   pruning empty inner sets and maps cleanly."
  [m k1 k2 val]
  (if-let [m1 (get m k1)]
    (if-let [s (get m1 k2)]
      (let [s' (disj s val)]
        (if (seq s')
          (assoc m k1 (assoc m1 k2 s'))
          (let [m1' (dissoc m1 k2)]
            (if (seq m1')
              (assoc m k1 m1')
              (dissoc m k1)))))
      m)
    m))

(defn retract-datoms-from-indexes
  "Retracts a sequence of `[e a v]` `datoms` from Datalog indexes `idx`,
   pruning empty sets and nested maps so `=` against `build-indexes` holds."
  [idx datoms]
  (reduce (fn [acc [e a v]]
            (-> acc
                (update :eav dissoc-index-entry e a v)
                (update :aev dissoc-index-entry a e v)
                (update :ave dissoc-index-entry a v e)))
          (or idx {:eav {} :aev {} :ave {}})
          datoms))

(defn build-indexes
  "Builds `:eav`, `:aev`, and `:ave` lookup maps from a sequence of `[e a v]` datoms."
  [datoms]
  (add-datoms-to-indexes {:eav {} :aev {} :ave {}} datoms))

(defn- entity-datoms-in
  "Returns all `[eid attr val]` datoms currently indexed for `eid` in `idx`."
  [idx eid]
  (for [[a vs] (get-in idx [:eav eid])
        v vs]
    [eid a v]))

(defn- subclass-term-prop?
  "True when proposition `p` contributes an edge to `hierarchy/db-index`."
  [p]
  (and (contains? hierarchy/subclass-relations (:r p))
       (map? (:a p)) (contains? (:a p) :term)
       (map? (:b p)) (contains? (:b p) :term)))

(defn- diff-map-section
  "Computes `[retract-eids add-tx-maps]` between `old-m` and `new-m` using
   `(eid-fn k)` and `(tx-fn k v)` when `(not (identical? old-m new-m))`."
  [old-m new-m eid-fn tx-fn]
  (let [om (or old-m {})
        nm (or new-m {})]
    (if (or (identical? om nm) (= om nm))
      [nil nil]
      (let [rem-eids (for [[k ov] om
                           :let [nv (get nm k)]
                           :when (not= ov nv)]
                       (eid-fn k))
            add-maps (for [[k nv] nm
                           :when (not= nv (get om k))]
                       (tx-fn k nv))]
        [rem-eids add-maps]))))

(defn- apply-metadata-delta
  "Applies diffs across non-proposition `db` maps (`:relations`, `:types`,
   `:type-bindings`, `:views`, `:projections`, `:contexts`, `:plugins`,
   `:commands`, `:hooks`, `:store-namespace`, `:store-links`) to `idx`."
  [idx old-db db-after]
  (let [sections [[:relations #(str "rel:" %) rel-tx-map]
                  [:types #(str "type:" %) type-tx-map]
                  [:type-bindings #(cap-entity-id "bind:" (str (node-entity-id (first %)) "|" (second %))) binding-tx-map]
                  [:views #(str "view:" %) (fn [k v] {:view/name k :view/edn (pr-str v)})]
                  [:projections #(str "proj:" %) (fn [k v] {:projection/name k :projection/edn (pr-str v)})]
                  [:contexts #(str "ctx:" %) (fn [k v] {:context/name k :context/edn (pr-str v)})]
                  [:plugins #(str "plugin:" %) plugin-tx-map]
                  [:commands #(str "cmd:" %) cmd-tx-map]
                  [:hooks #(str "hook:" %) hook-tx-map]]
        [rems adds] (reduce (fn [[rs as] [k eid-fn tx-fn]]
                              (let [[r a] (diff-map-section (get old-db k) (get db-after k) eid-fn tx-fn)]
                                [(into rs r) (into as a)]))
                            [[] []]
                            sections)
        old-ns (:store-namespace old-db)
        new-ns (:store-namespace db-after)
        ns-changed? (not= old-ns new-ns)
        rems (cond-> rems
               (and ns-changed? old-ns) (conj "kimun:store-namespace"))
        adds (cond-> adds
               (and ns-changed? new-ns) (conj {:meta/key "kimun:store-namespace" :meta/edn (pr-str new-ns)}))
        old-links (not-empty (:store-links old-db))
        new-links (not-empty (:store-links db-after))
        links-changed? (not= old-links new-links)
        rems (cond-> rems
               (and links-changed? old-links) (conj "kimun:store-links"))
        adds (cond-> adds
               (and links-changed? new-links) (conj {:meta/key "kimun:store-links" :meta/edn (pr-str new-links)}))]
    (if (and (empty? rems) (empty? adds))
      idx
      (-> idx
          (retract-datoms-from-indexes (mapcat #(entity-datoms-in idx %) rems))
          (add-datoms-to-indexes (mapcat tx-map->datoms adds))))))

(defn- fallback-db-after
  "Synthesizes `db-after` from `old-db`, `retract-sources`, and `delta-db` when
   caller passed nil `db-after`."
  [old-db retract-sources delta-db]
  (let [drop-set (set retract-sources)
        matches-retract? (fn [p]
                           (and (= :observed (:how p))
                                (or (contains? drop-set (db/prop-source-file p))
                                    (some #(contains? drop-set (:path %)) (:sources p)))))
        kept (if (seq drop-set)
               (into [] (remove matches-retract?) (:propositions old-db))
               (:propositions old-db))
        base-idx (into {} (map-indexed (fn [i p] [(:id p) i])) kept)
        base (assoc old-db :propositions kept :prop-index base-idx)]
    (if-not delta-db
      base
      (let [merged-props (reduce (fn [ps p]
                                   (if-let [i (get base-idx (:id p))]
                                     (assoc ps i p)
                                     (conj ps p)))
                                 kept
                                 (:propositions delta-db))
            merged-idx (into {} (map-indexed (fn [i p] [(:id p) i])) merged-props)]
        (-> base
            (assoc :propositions merged-props :prop-index merged-idx)
            (update :relations merge (:relations delta-db))
            (update :types merge (:types delta-db))
            (update :type-bindings merge (:type-bindings delta-db))
            (update :views merge (:views delta-db))
            (update :projections merge (:projections delta-db))
            (update :plugins merge (:plugins delta-db))
            (update :commands merge (:commands delta-db)))))))

(defn apply-delta-to-indexes
  "Incrementally updates Datalog indexes `idx` from `old-db` to `db-after`
   across retracted `retract-sources` and added/updated `delta-db`, without
   touching unchanged `vocab.*` or unchanged file datoms. Preserves strict `=`
   against `(db-indexes db-after)`."
  [idx old-db db-after retract-sources delta-db]
  (let [db-after (or db-after (when old-db (fallback-db-after old-db retract-sources delta-db)))]
    (cond
      (nil? db-after) (or idx {:eav {} :aev {} :ave {}})
      (or (nil? idx) (nil? old-db)) (build-indexes (db->datoms db-after))
      (identical? old-db db-after) idx
      :else
      (let [old-props (:propositions old-db)
            new-props (:propositions db-after)
            n-old (count old-props)
            n-new (count new-props)
            old-prop-index (:prop-index old-db)
            new-prop-index (:prop-index db-after)
            same-bindings? (or (identical? (:type-bindings old-db) (:type-bindings db-after))
                               (= (:type-bindings old-db) (:type-bindings db-after)))
            old-by-eid (if (empty? (:type-bindings old-db)) {} (bindings-by-eid old-db))
            new-by-eid (if same-bindings? old-by-eid (bindings-by-eid db-after))
            prefix-len (loop [i 0]
                         (if (and (< i n-old)
                                  (< i n-new)
                                  (identical? (nth old-props i) (nth new-props i)))
                           (recur (inc i))
                           i))
            ;; If type-bindings changed for a proposition entity in the identical prefix,
            ;; include those prop-eids for re-indexing.
            prefix-changed-props
            (if same-bindings?
              []
              (for [eid (distinct (concat (keys old-by-eid) (keys new-by-eid)))
                    :when (and (str/starts-with? eid "prop:")
                               (not= (get old-by-eid eid) (get new-by-eid eid)))
                    :let [pid (subs eid 5)
                          j (get new-prop-index pid)]
                    :when (and (some? j) (< j prefix-len))]
                [j (nth new-props j)]))
            [retract-eids seq-shifts add-props touched-nodes hidx-dirty?]
            (loop [i prefix-len
                   rems (mapv #(str "prop:" (:id (second %))) prefix-changed-props)
                   shifts []
                   adds (vec prefix-changed-props)
                   nodes {}
                   hdirty? false]
              (if (>= i n-old)
                [rems shifts adds nodes hdirty?]
                (let [p (nth old-props i)
                      pid (:id p)
                      peid (str "prop:" pid)
                      j (get new-prop-index pid)]
                  (if (nil? j)
                    (recur (inc i)
                           (conj rems peid)
                           shifts
                           adds
                           (-> nodes
                               (assoc (node-entity-id (:a p)) (:a p))
                               (assoc (node-entity-id (:b p)) (:b p)))
                           (or hdirty? (subclass-term-prop? p)))
                    (let [p' (nth new-props j)]
                      (if (and (= p p')
                               (or same-bindings?
                                   (= (get old-by-eid peid) (get new-by-eid peid))))
                        (recur (inc i)
                               rems
                               (if (not= i j) (conj shifts [peid i j]) shifts)
                               adds
                               nodes
                               hdirty?)
                        (recur (inc i)
                               (conj rems peid)
                               shifts
                               (conj adds [j p'])
                               (-> nodes
                                   (assoc (node-entity-id (:a p)) (:a p))
                                   (assoc (node-entity-id (:b p)) (:b p))
                                   (assoc (node-entity-id (:a p')) (:a p'))
                                   (assoc (node-entity-id (:b p')) (:b p')))
                               (or hdirty?
                                   (subclass-term-prop? p)
                                   (subclass-term-prop? p')))))))))
            [add-props touched-nodes hidx-dirty?]
            (loop [j prefix-len
                   adds add-props
                   nodes touched-nodes
                   hdirty? hidx-dirty?]
              (if (>= j n-new)
                [adds nodes hdirty?]
                (let [p' (nth new-props j)
                      pid (:id p')]
                  (if (nil? (get old-prop-index pid))
                    (recur (inc j)
                           (conj adds [j p'])
                           (-> nodes
                               (assoc (node-entity-id (:a p')) (:a p'))
                               (assoc (node-entity-id (:b p')) (:b p')))
                           (or hdirty? (subclass-term-prop? p')))
                    (recur (inc j) adds nodes hdirty?)))))
            ;; Any type-binding target whose bound types changed is also a touched node
            touched-nodes
            (if same-bindings?
              touched-nodes
              (reduce (fn [acc {:keys [target]}]
                        (let [eid (node-entity-id target)]
                          (if (not= (get old-by-eid eid) (get new-by-eid eid))
                            (assoc acc eid target)
                            acc)))
                      touched-nodes
                      (concat (vals (:type-bindings old-db))
                              (vals (:type-bindings db-after)))))
            ;; Any newly added prop whose eid previously existed as a non-prop node must be cleared first
            retract-eids
            (into retract-eids
                  (keep (fn [[_ p']]
                          (let [peid (str "prop:" (:id p'))]
                            (when (and (contains? (:eav idx) peid)
                                       (nil? (get old-prop-index (:id p'))))
                              peid))))
                  add-props)
            idx1 (-> idx
                     (retract-datoms-from-indexes (mapcat #(entity-datoms-in idx %) retract-eids))
                     (retract-datoms-from-indexes (map (fn [[peid old-s _]] [peid :prop/seq old-s]) seq-shifts))
                     (add-datoms-to-indexes (map (fn [[peid _ new-s]] [peid :prop/seq new-s]) seq-shifts))
                     (add-datoms-to-indexes (mapcat (fn [[seq-n p']] (tx-map->datoms (prop-tx-map new-by-eid seq-n p')))
                                                    add-props))
                     (apply-metadata-delta old-db db-after))
            ;; If a retracted proposition entity is still referenced by remaining propositions, treat as non-prop node
            touched-nodes
            (reduce (fn [acc peid]
                      (if (and (str/starts-with? peid "prop:")
                               (nil? (get new-prop-index (subs peid 5)))
                               (or (seq (get-in idx1 [:ave :prop/a peid]))
                                   (seq (get-in idx1 [:ave :prop/b peid]))
                                   (contains? new-by-eid peid)))
                        (assoc acc peid {:proposition (subs peid 5)})
                        acc))
                    touched-nodes
                    retract-eids)
            new-hidx-d (delay (hierarchy/db-index db-after))
            idx2 (if-not hidx-dirty?
                   idx1
                   (let [old-hidx (hierarchy/db-index old-db)
                         new-hidx @new-hidx-d]
                     (if (= old-hidx new-hidx)
                       idx1
                       (let [term-names (keys (get-in idx1 [:ave :term/name]))
                             changed-terms (for [t term-names
                                                 :let [old-anc (hierarchy/ancestors old-hidx t)
                                                       new-anc (hierarchy/ancestors new-hidx t)]
                                                 :when (not= old-anc new-anc)]
                                             [(str "term:" t) old-anc new-anc])
                             rem-anc (for [[eid old-anc _] changed-terms
                                           a old-anc]
                                       [eid :term/ancestor a])
                             add-anc (for [[eid _ new-anc] changed-terms
                                           a new-anc]
                                       [eid :term/ancestor a])]
                         (-> idx1
                             (retract-datoms-from-indexes rem-anc)
                             (add-datoms-to-indexes add-anc))))))
            [ent-rems ent-adds]
            (reduce-kv
             (fn [[rs as] eid node]
               (let [in-new-props? (and (str/starts-with? eid "prop:")
                                        (contains? new-prop-index (subs eid 5)))]
                 (if in-new-props?
                   [rs as]
                   (let [ref-after? (or (seq (get-in idx2 [:ave :prop/a eid]))
                                        (seq (get-in idx2 [:ave :prop/b eid]))
                                        (contains? new-by-eid eid))
                         in-old-props? (and (str/starts-with? eid "prop:")
                                            (contains? old-prop-index (subs eid 5)))
                         existed-non-prop? (and (contains? (:eav idx) eid)
                                                (not in-old-props?))]
                     (if ref-after?
                       (if existed-non-prop?
                         (if (not= (get old-by-eid eid) (get new-by-eid eid))
                           [(into rs (entity-datoms-in idx2 eid))
                            (into as (tx-map->datoms (node-entity-map @new-hidx-d node (get new-by-eid eid))))]
                           [rs as])
                         [rs (into as (tx-map->datoms (node-entity-map @new-hidx-d node (get new-by-eid eid))))])
                       (if (contains? (:eav idx2) eid)
                         [(into rs (entity-datoms-in idx2 eid)) as]
                         [rs as]))))))
             [[] []]
             touched-nodes)]
        (-> idx2
            (retract-datoms-from-indexes ent-rems)
            (add-datoms-to-indexes ent-adds))))))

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

(def ^:private aggregates
  "Aggregate functions a `:find` element `(f ?x)` may name, over the values of `?x`
   in a group (a bag: one value per distinct tuple of the find variables)."
  {'count count
   'count-distinct (comp count distinct)
   'sum #(reduce + 0 %)
   'min #(when (seq %) (reduce (fn [a b] (if (neg? (compare b a)) b a)) %))
   'max #(when (seq %) (reduce (fn [a b] (if (pos? (compare b a)) b a)) %))
   'avg #(when (seq %) (/ (reduce + 0 %) (count %)))
   'distinct (comp set distinct)})

(defn- aggregate-elem?
  "True when find element `x` is an aggregate call `(f ?v)`."
  [x]
  (and (seq? x) (contains? aggregates (first x)) (qvar? (last x))))

(defn- find-rows
  "The rows of `find-elems` over `results` (envs), Datomic style: without aggregates,
   the distinct tuples; with them, the distinct tuples of every variable named,
   grouped by the plain variables, each aggregate applied to its group's values."
  [find-elems results]
  (if-not (some aggregate-elem? find-elems)
    (distinct (map (fn [env] (mapv #(get env %) find-elems)) results))
    (let [vars (vec (distinct (map #(if (aggregate-elem? %) (last %) %) find-elems)))
          tuples (distinct (map (fn [env] (mapv #(get env %) vars)) results))
          pos (zipmap vars (range))
          keys-of (fn [tup] (mapv #(nth tup (pos %)) (remove aggregate-elem? find-elems)))
          groups (if (every? aggregate-elem? find-elems)
                   (if (seq tuples) {[] tuples} {})
                   (group-by keys-of tuples))]
      (for [[_ tups] groups]
        (mapv (fn [e]
                (if (aggregate-elem? e)
                  ((get aggregates (first e)) (map #(nth % (pos (last e))) tups))
                  (nth (first tups) (pos e))))
              find-elems)))))

(defn q-with-indexes
  "Evaluates a Datomic-style Datalog `query` against prebuilt `idx` and
   optional `:in` `inputs`. A `:find` element may be an aggregate `(f ?x)`, `f` one of
   count, count-distinct, sum, min, max, avg, distinct."
  [idx query & inputs]
  (let [{:keys [find-mode find-vars in where]} (parse-query-form query)
        has-source? (some #(= '$ %) in)
        all-inputs (if has-source? (cons nil inputs) inputs)
        {:keys [envs rules]} (parse-in-bindings in all-inputs)
        results (eval-clauses idx rules {} envs where)
        rows (find-rows find-vars results)]
    (case find-mode
      :rel (set rows)
      :coll (vec (distinct (map first rows)))
      :tuple (first rows)
      :scalar (ffirst rows))))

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
