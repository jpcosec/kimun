(ns kimun.query.datalog
  "The Datomic-style schema of `kimun.kernel.graph.db` and its projection to
   transaction maps and datoms: entities, propositions, relations, types, plugins,
   commands and hooks. `kimun.graph-query` answers Datalog over them."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.host.interface :as host]
            [kimun.base.interface.err :as err]
            [kimun.base.interface.ref :as ref]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.graph.interface.types :as types]))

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
