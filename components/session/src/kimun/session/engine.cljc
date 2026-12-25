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
            [kimun.graph-store.interface :as graph-store]
            [kimun.query.interface.datalog :as datalog]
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
;; Database engine: the in-memory one over the stored graph (`kimun.graph-store`)

(defn make-database-engine
  "An `EngineStore` over the database at `dir` (a path or `:mem`) of `project` and
   `branch`. What it takes is written after the call returns; `close-engine!` waits
   for it. Raises `:database/locked` when another process holds the database."
  [{h-opt :host :as config}]
  (let [h (or h-opt host/host)
        store (graph-store/open-store (select-keys config [:dir :project :branch]))
        mem (make-memory-engine h)
        closed (atom false)]
    (reify
      EngineStore
      (engine-kind [_] :database)
      (capabilities [_] #{:datalog :pull :warm-open :incremental :persistent})
      (open-warm! [this _config] this)
      (close-engine! [_]
        (when (compare-and-set! closed false true)
          (graph-store/release-store! store)))
      (read-watermark [_] (graph-store/latest-watermark store))
      (hydrate-db [_]
        (or (hydrate-db mem)
            (when-let [db (graph-store/latest-db store)]
              (apply-delta! mem {:db-after db :full-sync? true})
              db)))
      (apply-delta! [this delta]
        ;; a delta without `db` builds on the stored one, never on an empty one
        (when-not (or (:db-after delta) (:session-only? delta))
          (hydrate-db this))
        (let [result (apply-delta! mem delta)]
          (when-not (:session-only? delta)
            ;; without `db` what is stored is not what `mem` holds, which may
            ;; have what only the session says
            (graph-store/enqueue! store (:db-after delta) delta))
          result))
      (query-engine [_ q-spec inputs] (query-engine mem q-spec inputs))
      (pull-engine [_ pattern eid] (pull-engine mem pattern eid))
      (engine-schema [_] datalog/kimun-schema)
      (transact-raw! [_ items] (transact-raw! mem items))
      (list-activities [_] (graph-store/activities store))
      (engine-warnings [_]
        (if-let [e (graph-store/store-error store)]
          [(str "not stored in the database: " e)]
          []))

      contracts/DerivedEngine
      (sync! [this db]
        (apply-delta! this {:db-after db :full-sync? true})
        this)
      (query [this q-spec]
        (query-engine this q-spec []))
      (verify [_ db]
        (let [fresh (datalog/db->tx-data h db)
              stored (datalog/db->tx-data h (graph-store/stored-db store))]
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
