(ns kimun.lib.session.engine
  "Ring 2 persistent, incremental, and swappable engine protocol (`EngineStore`)
   plus watermark calculation over git blobs (`docs/v2/drafts/diseno-anillos-templates-y-paquetes.md`
   §2, `task-base-persistente-incremental-e-intercambiable-en-anillo-2`).

   Implements both `EngineStore` (warm open, watermark tracking, delta updates,
   canonical `db` hydration, PROV activities) and `DerivedEngine` (`sync!`,
   `query`, `verify`, `reset!`) for `:memory` and `:datalevin` backends."
  (:refer-clojure :exclude [reset!])
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.kernel.base.canon :as canon]
            [kimun.kernel.base.err :as err]
            [kimun.kernel.graph.db :as db]
            [kimun.kernel.ports.datalevin :as datalevin]
            [kimun.kernel.ports.default :as default-host]
            [kimun.kernel.ports.git :as git]
            [kimun.kernel.ports.treesitter :as ts]
            [kimun.kernel.projection.write :as write-seen]
            [kimun.kernel.query.datalog :as datalog]
            [kimun.lib.pkg.contracts :as contracts]))

(def engine-schema-version
  "Schema + extractor version included in every persisted `:kimun/watermark`."
  "2")

(defn datalevin-available?
  "True when the local Datalevin pod binary is discoverable via `ports.datalevin`."
  []
  (datalevin/available?))

(defprotocol EngineStore
  "Ring 2 persistent/swappable storage engine contract speaking canonical
   Ring 0 ops and DB maps."
  (engine-kind [this]
    "Keyword identifying this engine implementation (`:memory`, `:datalevin`, ...).")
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
    "Atomically applies `{:retract-sources :db-after :delta-db :activity :watermark :full-sync?}`.")
  (query-engine [this q-spec inputs]
    "Evaluates Datalog query `q-spec` with `inputs` against the engine.")
  (pull-engine [this pattern eid]
    "Extracts entity map matching `pattern` for `eid`.")
  (engine-schema [this]
    "Returns active schema map for introspection.")
  (transact-raw! [this items]
    "Applies engine-native transaction items when requested (`d-transact!` raw mode).")
  (list-activities [this]
    "Returns persisted `prov:Activity` records sorted by `:at`."))

;; ---------------------------------------------------------------------------
;; Watermark computation (never touches .kimun/seen.edn)

(defn- clean-rel
  "Normalizes relative file path by trimming leading `./` and backslashes."
  [p]
  (-> (str p)
      (str/replace "\\" "/")
      (str/replace #"^(\./)+" "")))

(defn decl-fingerprint
  "Canonical SHA-256 fingerprint over sorted declaration sources `{:file :text}`."
  [host decl-sources]
  (let [entries (->> (or decl-sources [])
                     (map (fn [{:keys [file text]}]
                            [(clean-rel file) (str text)]))
                     (sort-by first)
                     vec)]
    (canon/digest host {:schema-version engine-schema-version
                        :parser-version ts/parser-version
                        :declarations entries})))

(defn compute-watermark
  "Computes the current project watermark without opening clean git-tracked
   files: `{:schema-version :parser-version :head :decl-fp :files {path sha}}`.
   Clean tracked files keep their git blob SHA; dirty/staged/untracked files
   in `file-paths` use their working-tree byte SHA-256."
  [host root decl-sources file-paths]
  (let [head (try (git/repo-head root)
                  (catch clojure.lang.ExceptionInfo _ nil))
        clean-blobs (or (when head (git/blob-hashes root [".kimun"])) {})
        dirty-paths (if head
                      (into #{}
                            (comp (map :path) (remove str/blank?))
                            (git/changed-since root head [".kimun"]))
                      (set file-paths))
        candidates (into #{}
                         (comp (map clean-rel)
                               (remove #(str/starts-with? % "kimun/")))
                         file-paths)
        files-map (reduce (fn [m p]
                            (if (and (contains? clean-blobs p) (not (contains? dirty-paths p)))
                              (assoc m p (get clean-blobs p))
                              (if-let [h (write-seen/file-hash (fs/path root p))]
                                (assoc m p (str "sha256:" h))
                                m)))
                          {}
                          (sort candidates))]
    {:schema-version engine-schema-version
     :parser-version ts/parser-version
     :head head
     :decl-fp (decl-fingerprint host decl-sources)
     :files files-map}))

(defn diff-watermarks
  "Compares persisted `old-wm` with `new-wm` returning `{:mode :noop|:incremental-files|:rebuild
   :changed-files #{...} :deleted-files #{...}}`."
  [old-wm new-wm]
  (cond
    (or (nil? old-wm)
        (not= (:schema-version old-wm) (:schema-version new-wm))
        (not= (:parser-version old-wm) (:parser-version new-wm))
        (not= (:decl-fp old-wm) (:decl-fp new-wm)))
    {:mode :rebuild
     :changed-files (set (keys (:files new-wm)))
     :deleted-files #{}}

    (= (:files old-wm) (:files new-wm))
    {:mode :noop :changed-files #{} :deleted-files #{}}

    :else
    (let [old-f (or (:files old-wm) {})
          new-f (or (:files new-wm) {})
          deleted (into #{} (remove #(contains? new-f %)) (keys old-f))
          changed (into #{}
                        (filter (fn [p] (not= (get old-f p) (get new-f p))))
                        (keys new-f))]
      {:mode :incremental-files
       :changed-files changed
       :deleted-files deleted})))

;; ---------------------------------------------------------------------------
;; PROV activity helper

(defn prov-activity
  "Builds a normalized `prov:Activity` record for an actor mutation/delta."
  [host {:keys [actor at retract-sources asserted-ids used-hashes]}]
  (let [at-ts (or at (str (java.time.Instant/now)))
        actor-str (or (when (not (str/blank? (str actor))) (str actor)) "kimun")
        base {:actor actor-str
              :at at-ts
              :retract-sources (vec (sort (or retract-sources [])))
              :generated (vec (sort (or asserted-ids [])))
              :used (vec (sort-by first (or used-hashes {})))}
        id (canon/digest host base)]
    (assoc base :id id)))

;; ---------------------------------------------------------------------------
;; In-memory engine

(defn make-memory-engine
  "Creates an in-memory `EngineStore` + `contracts/DerivedEngine` backed by pure
   Ring 0 `kimun.kernel.query.datalog`."
  ([] (make-memory-engine default-host/host))
  ([host]
   (let [state (atom {:db nil :tx-data nil :watermark nil :activities []})]
     (reify
       EngineStore
       (engine-kind [_] :memory)
       (capabilities [_] #{:datalog :pull :incremental})
       (open-warm! [this _config] this)
       (close-engine! [_] nil)
       (read-watermark [_] (:watermark @state))
       (hydrate-db [_] (:db @state))
       (apply-delta! [_ {:keys [retract-sources db-after activity watermark]}]
         (let [base-db (or db-after
                           (when-let [cur (:db @state)]
                             (db/retract-source-files cur retract-sources))
                           (db/empty-db))
               tx (datalog/db->tx-data host base-db)]
           (swap! state (fn [s]
                          (cond-> (assoc s :db base-db :tx-data tx)
                            (some? watermark) (assoc :watermark watermark)
                            activity (update :activities conj activity))))
           {:ok true :propositions (count (:propositions base-db))}))
       (query-engine [_ q-spec inputs]
         (let [kdb (or (:db @state) (db/empty-db))]
           (apply datalog/datalog-q kdb q-spec inputs)))
       (pull-engine [_ pattern eid]
         (let [kdb (or (:db @state) (db/empty-db))]
           (datalog/db-pull kdb pattern eid)))
       (engine-schema [_] datalog/kimun-schema)
       (transact-raw! [_ items]
         (err/raise :session/invalid-arg
                    "in-memory `d-transact!` expects kernel op maps `{:op ...}`"
                    {:tx items}))
       (list-activities [_] (vec (sort-by :at (:activities @state))))

       contracts/DerivedEngine
       (sync! [this db]
         (let [tx (datalog/db->tx-data host db)]
           (clojure.core/reset! state (assoc @state :db db :tx-data tx))
           this))
       (query [_ q-spec]
         (let [{:keys [db]} @state]
           (when-not db
             (err/raise :pkg/engine-not-synced "Memory engine must be synced before query" {}))
           (datalog/datalog-q db q-spec)))
       (verify [_ db]
         (let [{cached-tx :tx-data} @state
               fresh-tx (datalog/db->tx-data host db)]
           {:ok (boolean (and cached-tx (= cached-tx fresh-tx)))
            :cached-entities (count (or cached-tx []))
            :fresh-entities (count fresh-tx)}))
       (reset! [this]
         (clojure.core/reset! state {:db nil :tx-data nil :watermark nil :activities []})
         this)))))

;; ---------------------------------------------------------------------------
;; Persistent Datalevin LMDB engine

(defn- pull-all-tx-maps
  "Fetches persisted lossless entity maps from Datalevin connection `conn`."
  [conn]
  (let [props (->> (datalevin/q '[:find ?seq ?s :where [?e :prop/edn ?s] [?e :prop/seq ?seq]] conn)
                   (sort-by first)
                   (mapv (fn [[seq-n s]] {:prop/seq seq-n :prop/edn s})))
        rels (mapv (fn [[k s]] {:rel/name k :rel/edn s})
                   (datalevin/q '[:find ?k ?s :where [?e :rel/name ?k] [?e :rel/edn ?s]] conn))
        types (mapv (fn [[k s]] {:type/name k :type/edn s})
                    (datalevin/q '[:find ?k ?s :where [?e :type/name ?k] [?e :type/edn ?s]] conn))
        binds (mapv (fn [s] {:binding/edn s})
                    (datalevin/q '[:find [?s ...] :where [_ :binding/edn ?s]] conn))
        views (mapv (fn [[k s]] {:view/name k :view/edn s})
                    (datalevin/q '[:find ?k ?s :where [?e :view/name ?k] [?e :view/edn ?s]] conn))
        projs (mapv (fn [[k s]] {:projection/name k :projection/edn s})
                    (datalevin/q '[:find ?k ?s :where [?e :projection/name ?k] [?e :projection/edn ?s]] conn))
        ctxs (mapv (fn [[k s]] {:context/name k :context/edn s})
                   (datalevin/q '[:find ?k ?s :where [?e :context/name ?k] [?e :context/edn ?s]] conn))
        plugins (mapv (fn [[k s]] {:plugin/name k :plugin/edn s})
                      (datalevin/q '[:find ?k ?s :where [?e :plugin/name ?k] [?e :plugin/edn ?s]] conn))
        cmds (mapv (fn [[k s]] {:command/key k :command/edn s})
                   (datalevin/q '[:find ?k ?s :where [?e :command/key ?k] [?e :command/edn ?s]] conn))
        hooks (mapv (fn [[k s]] {:hook/name k :hook/edn s})
                    (datalevin/q '[:find ?k ?s :where [?e :hook/name ?k] [?e :hook/edn ?s]] conn))
        metas (mapv (fn [[k s]] {:meta/key k :meta/edn s})
                    (datalevin/q '[:find ?k ?s :where [?e :meta/key ?k] [?e :meta/edn ?s]] conn))]
    (concat props rels types binds views projs ctxs plugins cmds hooks metas)))

(defn- retract-observed-eids
  "Finds Datalevin entity IDs of `:observed` propositions from `sources`."
  [conn sources]
  (if (empty? sources)
    []
    (vec (datalevin/q '[:find [?e ...]
                        :in $ [?f ...]
                        :where
                        [?e :prop/source-file ?f]
                        [?e :proposition/how :observed]]
                      conn (vec sources)))))

(defn- all-derived-eids
  "Finds all derived entity IDs (excluding `:activity/id` provenance) for full rebuilds."
  [conn]
  (let [attrs [:prop/id :rel/name :type/name :binding/key :view/name
               :projection/name :context/name :plugin/name :command/key :hook/name :entity/id]]
    (->> attrs
         (mapcat (fn [a] (datalevin/q (vector :find ['?e '...] :where ['?e a '_]) conn)))
         distinct
         vec)))

(defn make-datalevin-engine
  "Creates a Datalevin LMDB `EngineStore` + `contracts/DerivedEngine`.
   Accepts optional `{:dir path :host host}`; nil `:dir` creates an ephemeral
   in-memory Datalevin pod connection."
  ([] (make-datalevin-engine {}))
  ([{:keys [dir host]}]
   (let [h (or host default-host/host)
         st (atom {:dir (when (and dir (not (str/blank? (str dir)))) (str dir))
                   :conn nil
                   :schema datalog/kimun-schema})]
     (letfn [(ensure-conn! []
               (or (:conn @st)
                   (let [conn (datalevin/open-conn (:dir @st) (:schema @st))]
                     (swap! st assoc :conn conn)
                     conn)))]
       (reify
         EngineStore
         (engine-kind [_] :datalevin)
         (capabilities [_] #{:datalog :pull :warm-open :incremental :persistent})
         (open-warm! [this config]
           (when-let [d (:dir config)]
             (swap! st assoc :dir (str d)))
           (ensure-conn!)
           this)
         (close-engine! [_]
           (when-let [conn (:conn @st)]
             (datalevin/close-conn conn)
             (swap! st assoc :conn nil))
           nil)
         (read-watermark [_]
           (let [conn (ensure-conn!)
                 pulled (datalevin/pull conn '[:meta/key :meta/edn] [:meta/key "kimun:watermark"])]
             (when-let [s (:meta/edn pulled)]
               (edn/read-string s))))
         (hydrate-db [_]
           (let [conn (ensure-conn!)
                 maps (pull-all-tx-maps conn)]
             (when (or (seq maps)
                       (some? (:meta/edn (datalevin/pull conn '[:meta/edn] [:meta/key "kimun:watermark"]))))
               (datalog/tx-maps->db maps))))
         (apply-delta! [_ {:keys [retract-sources db-after delta-db activity watermark full-sync? seq-offset]}]
           (let [conn (ensure-conn!)
                 retracts (cond
                            full-sync?
                            (mapv #(vector :db/retractEntity %) (all-derived-eids conn))

                            (seq retract-sources)
                            (mapv #(vector :db/retractEntity %) (retract-observed-eids conn retract-sources))

                            :else [])
                 payload-db (or delta-db db-after)
                 upserts (if payload-db
                           (datalog/db->tx-data h payload-db {:seq-offset (long (or seq-offset 0))})
                           [])
                 wm-tx (when watermark
                         [{:meta/key "kimun:watermark"
                           :meta/edn (pr-str watermark)}])
                 act-tx (when activity
                          [{:activity/id (:id activity)
                            :activity/actor (:actor activity)
                            :activity/at (:at activity)
                            :activity/edn (pr-str activity)}])
                 tx-writes (vec (concat upserts wm-tx act-tx))]
             (when (seq retracts)
               (datalevin/transact! conn retracts))
             (when (seq tx-writes)
               (datalevin/transact! conn tx-writes))
             {:ok true :tx-count (+ (count retracts) (count tx-writes))}))
         (query-engine [_ q-spec inputs]
           (apply datalevin/q q-spec (ensure-conn!) inputs))
         (pull-engine [_ pattern eid]
           (datalevin/pull (ensure-conn!) pattern eid))
         (engine-schema [_]
           (datalevin/schema (ensure-conn!)))
         (transact-raw! [_ items]
           (let [conn (ensure-conn!)]
             (datalevin/transact! conn items)
             {:backend :datalevin :tx-count (count items)}))
         (list-activities [_]
           (let [conn (ensure-conn!)]
             (->> (datalevin/q '[:find [?s ...] :where [_ :activity/edn ?s]] conn)
                  (map edn/read-string)
                  (sort-by :at)
                  vec)))

         contracts/DerivedEngine
         (sync! [this db]
           (let [conn (ensure-conn!)
                 retracts (mapv #(vector :db/retractEntity %) (all-derived-eids conn))
                 upserts (datalog/db->tx-data h db)]
             (when (seq retracts)
               (datalevin/transact! conn retracts))
             (when (seq upserts)
               (datalevin/transact! conn upserts))
             this))
         (query [_ q-spec]
           (let [conn (ensure-conn!)]
             (datalevin/q q-spec conn)))
         (verify [_ db]
           (let [conn (ensure-conn!)
                 hydrated (datalog/tx-maps->db (pull-all-tx-maps conn))
                 fresh-tx (datalog/db->tx-data h db)
                 hyd-tx (datalog/db->tx-data h hydrated)]
             {:ok (= fresh-tx hyd-tx)
              :cached-entities (count hyd-tx)
              :fresh-entities (count fresh-tx)}))
         (reset! [this]
           (let [conn (ensure-conn!)
                 eids (all-derived-eids conn)]
             (when (seq eids)
               (datalevin/transact! conn (mapv #(vector :db/retractEntity %) eids)))
             this)))))))

(defn load-engine-configs
  "Loads optional external engine configurations from `$KIMUN_ENGINE_CONFIG`
   or `~/.config/kimun/engines.edn` (outside git). Returns `{}` when absent."
  ([] (load-engine-configs (System/getenv "KIMUN_ENGINE_CONFIG")))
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
