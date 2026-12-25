(ns kimun.session.engine
  "The engine of a session (`EngineStore`): in memory, or in memory and stored in
   the project's database. Queries run over the `db` map in memory."
  (:refer-clojure :exclude [reset!])
  (:require [kimun.host.interface :as host]
            [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.base.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.database.interface :as database]
            [kimun.query.interface.datalog :as datalog]
            [kimun.query.interface.stored :as stored]
            [kimun.package-contract.interface :as contracts]))

(defprotocol EngineStore
  "Ring 2 persistent/swappable storage engine contract speaking canonical
   Ring 0 ops and DB maps."
  (engine-kind [this]
    "Keyword identifying this engine implementation (`:memory`, `:database`, ...).")
  (capabilities [this]
    "Set of supported capability keywords (e.g. `#{:datalog :pull :warm-open :incremental}`).")
  (open-warm! [this config]
    "Opens or attaches storage according to `config` without clearing existing state.")
  (close-engine! [this]
    "Closes open connections or handles held by this engine.")
  (read-watermark [this]
    "Returns persisted `:kimun/watermark` map, or nil when absent/uninitialized.")
  (hydrate-db [this]
    "Losslessly reconstructs canonical Ring 0 `db` from persisted state, or nil when uninitialized.")
  (apply-delta! [this delta]
    "Atomically applies `{:retract-sources :db-after :delta-db :activity :watermark
     :full-sync? :session-only?}`. With `:session-only?` queries answer with
     `:db-after` and nothing is stored.")
  (query-engine [this q-spec inputs]
    "Evaluates Datalog query `q-spec` with `inputs` against the engine.")
  (pull-engine [this pattern eid]
    "Extracts entity map matching `pattern` for `eid`.")
  (engine-schema [this]
    "Returns active schema map for introspection.")
  (transact-raw! [this items]
    "Applies engine-native transaction items when requested (`d-transact!` raw mode).")
  (list-activities [this]
    "Returns persisted `prov:Activity` records sorted by `:at`.")
  (engine-warnings [this]
    "Strings saying what this engine could not store."))

;; ---------------------------------------------------------------------------
;; In-memory engine

(defn make-memory-engine
  "Creates an in-memory `EngineStore` + `contracts/DerivedEngine` backed by pure
   Ring 0 `kimun.kernel.query.datalog`."
  ([] (make-memory-engine host/host))
  ([host]
   (let [state (atom {:db nil :idx nil :tx-data nil :watermark nil :activities []})]
     (reify
       EngineStore
       (engine-kind [_] :memory)
       (capabilities [_] #{:datalog :pull :incremental})
       (open-warm! [this _config] this)
       (close-engine! [_] nil)
       (read-watermark [_] (:watermark @state))
       (hydrate-db [_] (:db @state))
       (apply-delta! [_ {:keys [retract-sources db-after delta-db activity watermark full-sync?]}]
         (let [old-state @state
               old-db (:db old-state)
               old-idx (:idx old-state)
               base-db (or db-after
                           (when old-db
                             (if (seq retract-sources)
                               (db/retract-source-files old-db retract-sources)
                               old-db))
                           (db/empty-db))
               idx-d (cond
                       (and (not full-sync?)
                            old-idx
                            (realized? old-idx)
                            old-db
                            (identical? old-db base-db))
                       old-idx

                       (and (not full-sync?)
                            old-idx
                            (realized? old-idx)
                            old-db
                            (or (seq retract-sources) delta-db (not (identical? old-db base-db))))
                       (let [new-idx (datalog/apply-delta-to-indexes @old-idx old-db base-db retract-sources delta-db)]
                         (doto (delay new-idx) deref))

                       :else
                       (delay (datalog/db-indexes base-db)))
               tx-d (delay (datalog/db->tx-data host base-db))]
           (swap! state (fn [s]
                          (cond-> (assoc s :db base-db :idx idx-d :tx-data tx-d)
                            (some? watermark) (assoc :watermark watermark)
                            activity (update :activities conj activity))))
           {:ok true :propositions (count (:propositions base-db))}))
       (query-engine [_ q-spec inputs]
         (if-let [idx-d (:idx @state)]
           (apply datalog/q-with-indexes @idx-d q-spec inputs)
           (apply datalog/datalog-q (db/empty-db) q-spec inputs)))
       (pull-engine [_ pattern eid]
         (if-let [idx-d (:idx @state)]
           (datalog/pull-with-indexes @idx-d pattern eid)
           (datalog/db-pull (db/empty-db) pattern eid)))
       (engine-schema [_] datalog/kimun-schema)
       (transact-raw! [_ items]
         (err/raise :session/invalid-arg
                    "in-memory `d-transact!` expects kernel op maps `{:op ...}`"
                    {:tx items}))
       (list-activities [_] (vec (sort-by :at (:activities @state))))
       (engine-warnings [_] [])

       contracts/DerivedEngine
       (sync! [this db]
         (let [idx-d (delay (datalog/db-indexes db))
               tx-d (delay (datalog/db->tx-data host db))]
           (clojure.core/reset! state (assoc @state :db db :idx idx-d :tx-data tx-d))
           this))
       (query [_ q-spec]
         (let [{:keys [db idx]} @state]
           (when-not db
             (err/raise :pkg/engine-not-synced "Memory engine must be synced before query" {}))
           (datalog/q-with-indexes @idx q-spec)))
       (verify [_ db]
         (let [{cached-tx :tx-data} @state
               fresh-tx (datalog/db->tx-data host db)]
           {:ok (boolean (and cached-tx (= @cached-tx fresh-tx)))
            :cached-entities (if cached-tx (count @cached-tx) 0)
            :fresh-entities (count fresh-tx)}))
       (reset! [this]
         (clojure.core/reset! state {:db nil :idx nil :tx-data nil :watermark nil :activities []})
         this)))))


;; ---------------------------------------------------------------------------
;; Database engine: the in-memory one, published to `kimun.database`

(def ^:private max-activities 500)

(defn- load-state
  "What the database of `conn` holds, with the publication it was read at."
  [conn]
  (let [v (database/db conn)
        rows (update-vals stored/queries #(database/q % v))]
    (assoc (stored/read-state rows) :t (:t v) :complete? (database/complete? v))))

(defn- usable
  "The stored value of `state`, or nil when nothing was written to its end."
  [{:keys [value complete?]}]
  (when complete? value))

(defn- db-of
  "The kernel `db` of the stored `value`."
  [value]
  (dissoc value ::watermark ::files ::activities))

(defn- next-value
  "What to store after `delta` left the kernel `db`: the watermark, its files and
   the activities travel as entries of the same map. The files tree of a watermark
   is derived from its files and is not stored."
  [old db {:keys [watermark activity full-sync?]}]
  (let [acts (cond-> (or (::activities old) {})
               activity (assoc [(:at activity) (:id activity)] activity))
        acts (apply dissoc acts (drop-last max-activities (sort (keys acts))))
        wm (cond
             watermark (dissoc watermark :files :files-tree)
             (not full-sync?) (::watermark old))
        files (cond watermark (:files watermark)
                    (not full-sync?) (::files old))]
    (cond-> db
      wm (assoc ::watermark wm ::files (or files {}))
      (seq acts) (assoc ::activities acts))))

(defn make-database-engine
  "An `EngineStore` over the database at `dir` (a path or `:mem`) of `project` and
   `branch`. Raises `:database/locked` when another process holds it."
  [{:keys [dir project branch] h-opt :host :or {project "kimun" branch "main"}}]
  (let [h (or h-opt host/host)
        conn (database/open {:storage-dir dir :project project :branch branch})
        mem (make-memory-engine h)
        state (atom nil)
        warnings (atom [])
        current (fn []
                  (let [s @state
                        t (:t (database/db conn))]
                    (if (= t (:t s)) s (clojure.core/reset! state (load-state conn)))))
        publish (fn [db delta]
                  (let [s (current)
                        wm (:watermark delta)
                        {:keys [ops] new-state :state}
                        (stored/publication s (next-value (:value s) db delta))]
                    (if (and (empty? ops) (:complete? s))
                      (clojure.core/reset! state (merge s new-state))
                      (let [{:keys [t]} (database/publish! conn {:basis (:t s)
                                                                 :head (:head wm)
                                                                 :files-root (:merkle-root wm)
                                                                 :rules (:decl-fp wm)
                                                                 :ops ops})]
                        (clojure.core/reset! state (assoc new-state :t t :complete? true))))))]
    (reify
      EngineStore
      (engine-kind [_] :database)
      (capabilities [_] #{:datalog :pull :warm-open :incremental :persistent})
      (open-warm! [this _config] this)
      (close-engine! [_] (database/close! conn))
      (read-watermark [_]
        (let [v (usable (current))]
          (some-> (::watermark v) (assoc :files (::files v)))))
      (hydrate-db [_]
        (or (hydrate-db mem)
            (when-let [v (usable (current))]
              (let [db (db-of v)]
                (apply-delta! mem {:db-after db :full-sync? true})
                db))))
      (apply-delta! [this delta]
        ;; a delta without `db` builds on the stored one, never on an empty one
        ;; nor on what only the session says, which `mem` may hold
        (when-not (or (:db-after delta) (:session-only? delta))
          (hydrate-db this))
        (if (:session-only? delta)
          (apply-delta! mem delta)
          (let [result (apply-delta! mem delta)
                db (or (:db-after delta)
                       (db/retract-source-files (db-of (or (:value (current)) (db/empty-db)))
                                                (:retract-sources delta)))]
            (try
              (try
                (publish db delta)
                (catch clojure.lang.ExceptionInfo e
                  (if (= :database/conflict (:type (ex-data e)))
                    (do (clojure.core/reset! state nil) (publish db delta))
                    (throw e))))
              (catch clojure.lang.ExceptionInfo e
                (if (= :database/string-too-long (:type (ex-data e)))
                  (let [w (str "not stored in the database: " (ex-message e))]
                    (swap! warnings #(vec (distinct (conj % w))))
                    (binding [*out* *err*] (println (str "kimun: " w))))
                  (throw e))))
            result)))
      (query-engine [_ q-spec inputs] (query-engine mem q-spec inputs))
      (pull-engine [_ pattern eid] (pull-engine mem pattern eid))
      (engine-schema [_] datalog/kimun-schema)
      (transact-raw! [_ items] (transact-raw! mem items))
      (list-activities [_]
        (vec (sort-by :at (vals (::activities (:value (current)))))))
      (engine-warnings [_] @warnings)

      contracts/DerivedEngine
      (sync! [this db]
        (apply-delta! this {:db-after db :full-sync? true})
        this)
      (query [this q-spec]
        (query-engine this q-spec []))
      (verify [_ db]
        (let [fresh (datalog/db->tx-data h db)
              stored (datalog/db->tx-data h (db-of (or (:value (load-state conn)) (db/empty-db))))]
          {:ok (= fresh stored)
           :cached-entities (count stored)
           :fresh-entities (count fresh)}))
      (reset! [this]
        (apply-delta! this {:db-after (db/empty-db) :full-sync? true})
        this))))

(defn load-engine-configs
  "Loads optional external engine configurations from `$KIMUN_ENGINE_CONFIG`
   or `~/.config/kimun/engines.edn` (outside git). Returns `{}` when absent."
  ([] (load-engine-configs (host/getenv "KIMUN_ENGINE_CONFIG")))
  ([explicit-path]
   (let [home (System/getProperty "user.home")
         p (or (when (and explicit-path (not (str/blank? explicit-path))) explicit-path)
               (when (not (str/blank? home))
                 (str (fs/path home ".config" "kimun" "engines.edn"))))]
     (if (and p (fs/regular-file? p))
       (try (let [m (edn/read-string (slurp (str p)))]
              (if (map? m) m {}))
            (catch Exception _ {}))
       {}))))
