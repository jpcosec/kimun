(ns kimun.graph-query.core
  "A view of a kimun db in a Datomic database in memory, and the queries over it.
   The view holds the datoms `kimun.datom-mapping.datalog` reads, without the `*-edn`
   attributes, a reference as the id string it points to."
  (:require [clojure.set :as set]
            [clojure.string :as str]
            [clojure.walk :as walk]
            [kimun.kernel.interface.err :as err]
            [kimun.database.interface :as database]
            [kimun.graph-query.hierarchy :as hierarchy]
            [kimun.graph-query.translate :as translate]
            [kimun.graph.interface.hierarchy :as graph-hierarchy]
            [kimun.datom-mapping.interface.datalog :as datalog]))

(def ^:private attributes
  "`{attr [value-type cardinality]}` of the view: `kimun-schema` without the EDN
   copies, a reference held as a string."
  (into {}
        (for [[a {type :db/valueType cardinality :db/cardinality}] datalog/kimun-schema
              :when (not (re-find #"(^|-)edn$" (name a)))]
          [a [(if (= :db.type/ref type) :db.type/string type)
              (or cardinality :db.cardinality/one)]])))

(def ^:private types (update-vals attributes first))

(def ^:private schema
  (into [{:db/ident translate/eid :db/valueType :db.type/string
          :db/cardinality :db.cardinality/one :db/unique :db.unique/identity}
         {:db/ident translate/none :db/valueType :db.type/string
          :db/cardinality :db.cardinality/one}]
        (for [[a [type cardinality]] (sort-by key attributes)]
          {:db/ident a :db/valueType type :db/cardinality cardinality})))

(def ^:private known
  "What a query or a pull may name: an attribute of kimun, in the view or not."
  (conj (set (keys datalog/kimun-schema)) :entity/id :entity/kind :entity/label))

(def ^:private entities-per-tx 2000)

;; ---------------------------------------------------------------------------
;; The datoms of a db, as `{id {attr #{value}}}`

(defn- held?
  "True when the value of `type` fits in the database."
  [type v]
  (case type
    :db.type/string (string? v)
    :db.type/keyword (keyword? v)
    :db.type/long (int? v)))

(defn- note-long
  "`acc` knowing the text behind the stand-in of `v`, when it has one."
  [acc v]
  (let [s (database/stand-in v)]
    (cond-> acc (not (identical? s v)) (assoc-in [:longs s] v))))

(defn- add-datom [acc [id a v]]
  (if-let [type (types a)]
    (if (held? type v)
      (-> acc (note-long id) (note-long v) (update-in [:data id a] (fnil conj #{}) v))
      (update acc :omitted conj [id a]))
    acc))

(defn- collect [datoms]
  (reduce add-datom {:data {} :omitted #{} :longs {}} datoms))

(defn- appended
  "The propositions `db` adds at the end of `old`, when that is all that changed and
   none of them moves the hierarchy; else nil."
  [old db]
  (let [before (:propositions old)
        after (:propositions db)
        n (count before)]
    (when (and (<= n (count after))
               (every? true? (map identical? before after))
               (= (dissoc old :propositions :prop-index) (dissoc db :propositions :prop-index)))
      (let [new (vec (drop n after))]
        (when (not-any? #(graph-hierarchy/subclass-relations (:r %)) new)
          new)))))

(defn- with-appended
  "`collected` plus the entities `new` propositions bring; nil when one of them was
   already there as something else."
  [collected db new]
  (let [seen (:data collected)
        maps (filter :entity/id
                     (datalog/db->tx-data nil (assoc db :propositions new)
                                          {:seq-offset (- (count (:propositions db)) (count new))}))
        prop-ids (into #{} (map #(str "prop:" (:id %))) new)]
    (when-not (some #(contains? seen %) prop-ids)
      (let [added (collect
                   (for [m maps
                         :let [id (:entity/id m)]
                         :when (not (contains? seen id))
                         [a v] m
                         v (if (= :db.cardinality/many (second (attributes a))) v [v])]
                     [id a (if (and (#{:prop/a :prop/b} a) (vector? v)) (second v) v)]))]
        {:data (merge seen (:data added))
         :omitted (into (:omitted collected) (:omitted added))
         :longs (merge (:longs collected) (:longs added))
         :changed (keys (:data added))}))))

(defn- ops
  "The transaction items that turn the entities `ids` from `old` into `new`."
  [old new ids]
  (for [id ids
        :let [was (get old id)
              now (get new id)]
        :when (not= was now)
        :let [fit database/stand-in
              ref [translate/eid (fit id)]]
        op (if-not now
             [[:db/retractEntity ref]]
             (concat
              (for [[a vs] was
                    :let [many? (= :db.cardinality/many (second (attributes a)))]
                    v vs
                    ;; a new value of a single attribute replaces the old one
                    :when (if many? (not (contains? (get now a) v)) (not (contains? now a)))]
                [:db/retract ref a (fit v)])
              [(into {translate/eid (fit id)}
                     (for [[a vs] now]
                       [a (if (= :db.cardinality/many (second (attributes a))) (mapv fit vs) (fit (first vs)))]))]))]
    op))

;; ---------------------------------------------------------------------------
;; The view

(defn open
  "A view with nothing in it; no database exists until the first query."
  []
  {:token (str (random-uuid))
   :state (atom {:db nil :applied nil :conn nil :data {} :omitted #{} :longs {} :closed? false})})

(defn refresh!
  "Makes the next query of `view` answer over `db`."
  [{:keys [state]} db]
  (swap! state assoc :db db)
  nil)

(defn- say-omitted! [omitted]
  (binding [*out* *err*]
    (println (str "kimun: " (count omitted) " values do not fit in the query view and are not in it, "
                  "the first " (pr-str (first (sort-by str omitted)))))))

(defn- sync!
  "Brings the database of `view` up to its db; returns the state."
  [{:keys [token state]}]
  (let [{:keys [db applied conn data omitted longs closed?] :as s} @state]
    (when closed?
      (err/raise :database/closed "the query view is closed" {}))
    (if (and conn (identical? db applied))
      s
      (let [conn (or conn (database/open {:storage-dir :mem :project "graph-query"
                                          :branch token :schema schema}))
            new (or (some->> (when applied (appended applied db))
                             (with-appended {:data data :omitted omitted :longs longs} db))
                    (collect (datalog/db->datoms db)))
            changed (or (:changed new)
                        (into (set (keys data)) (keys (:data new))))]
        ;; kept at once: a failed transaction must not leak the database
        (swap! state assoc :conn conn)
        (try
          (doseq [tx (partition-all entities-per-tx (ops data (:data new) changed))]
            (database/transact! conn tx))
          (catch Throwable t
            ;; half written: the next query builds the view again
            (database/close! conn)
            (swap! state assoc :conn nil :applied nil :data {} :omitted #{} :longs {})
            (throw t)))
        (when (seq (set/difference (:omitted new) omitted))
          (say-omitted! (:omitted new)))
        (hierarchy/register! token db)
        (swap! state assoc :applied db :data (:data new) :omitted (:omitted new) :longs (:longs new))))))

(defn- shape [mode rows]
  (case mode
    :rel (into #{} (map vec) rows)
    :coll (vec (distinct (map first rows)))
    :tuple (some-> (first rows) vec)
    :scalar (ffirst rows)))

(defn- run
  "`database/q`, what it raises told as a `:datalog/*` error. A string that does not
   fit goes in as its stand-in and comes out as its `longs` text."
  [query conn args longs]
  (try (let [fit #(walk/prewalk database/stand-in %)
             rows (apply database/q (fit query) (database/db conn) (fit args))]
         (if (empty? longs) rows (walk/postwalk #(if (string? %) (get longs % %) %) rows)))
       (catch Exception e
         (if (some-> (ex-data e) :type namespace (= "datalog"))
           (throw e)
           (err/raise :datalog/invalid-query (str "the query failed: " (ex-message e)) {:query query})))))

(defn q
  "Answers `query` over the db of `view` as `kimun.datom-mapping.datalog` does."
  [{:keys [token state] :as view} query inputs]
  (locking state
    (let [translated (translate/translate {:types types :known known :token token} query inputs)]
      (if (contains? translated :empty)
        (:empty translated)
        (let [{:keys [conn]} (sync! view)]
          (shape (:mode translated) (run (:query translated) conn (:args translated) (:longs @state))))))))

(defn- resolve-id
  "The id `eid-or-ref` names: itself, or the first entity a lookup ref finds."
  [conn longs eid-or-ref]
  (if-not (and (vector? eid-or-ref) (= 2 (count eid-or-ref)))
    eid-or-ref
    (let [[a v] eid-or-ref
          type (types a)]
      (when (and type (held? type v))
        (first (sort (map first (run {:find '[?id] :in '[$ ?v]
                                      :where [['?e a '?v] ['?e translate/eid '?id]]}
                                     conn [v] longs))))))))

(defn pull
  "The map of the attributes `pattern` (`[*]` or keywords) of the entity
   `eid-or-ref`; nil when there is none."
  [{:keys [state] :as view} pattern eid-or-ref]
  (when-not (and (vector? pattern) (every? #(or (keyword? %) (= '* %)) pattern))
    (err/raise :datalog/invalid-query (str "a pull pattern is [*] or attributes, got " (pr-str pattern))
               {:pattern pattern}))
  (run! #(translate/check-attribute! known %) pattern)
  (locking state
    (let [{:keys [conn data]} (sync! view)]
      (when-let [found (get data (resolve-id conn (:longs @state) eid-or-ref))]
        (into {}
              (for [a (if (some #{'*} pattern) (sort (keys found)) pattern)
                    :let [vs (get found a)]
                    :when vs]
                [a (if (= :db.cardinality/many (second (attributes a))) (vec (sort vs)) (first vs))]))))))

(defn open-databases
  "How many views hold a database: each registers its hierarchy with it."
  []
  (hierarchy/registered))

(defn close!
  "Closes `view` and frees its database."
  [{:keys [token state]}]
  (locking state
    (when-let [conn (:conn @state)]
      (database/close! conn))
    (hierarchy/forget! token)
    (reset! state {:db nil :applied nil :conn nil :data {} :omitted #{} :longs {} :closed? true}))
  nil)
