(ns kimun.project-session.core
  "Opening the session of a project: its declarations, readers and projections, over the
   project's database or in memory, and keeping it current when files change."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.base.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.declaration.interface :as declare]
            [kimun.source-reading.interface.reading :as reading]
            [kimun.source-reading.interface.cache :as reading-cache]
            [kimun.graph.interface.db :as db]
            [kimun.typed-document.interface :as typed-document]
            [kimun.pkg.interface.resolver :as pkg-resolver]
            [kimun.host.interface :as host]
            [kimun.git.interface :as git]
            [kimun.include.interface :as include]
            [kimun.session.interface.engine :as engine]
            [kimun.session.interface.session :as session]
            [kimun.watermark.interface :as watermark]))

(def project-dir
  "Convention directory holding governed declarations and plugins (`kimun/`)."
  "kimun")

(def base-plugins
  "Declarative descriptors for Kimun's baseline CLI groups and core kernel plugins."
  [{:name "eval"
    :doc "Evaluate Clojure S-expressions and Datomic Datalog queries against the kernel DB/REPL"
    :commands {"eval" {:doc "Evaluate S-expression(s) (same as passing `'(...)'` directly)"}}}
   {:name "repl"
    :doc "Interactive or piped Clojure S-expression REPL over the kernel DB and plugins"
    :commands {"start" {:doc "Start stateful S-expression REPL loop reading stdin"}}}
   {:name "plugins"
    :doc "List and inspect active baseline and project-governed plugins (`kimun/plugins/*.clj`)"
    :commands {"list" {:doc "List all registered plugins and their commands"}
               "show" {:doc "Show details for one named plugin"}}}
   {:name "types"
    :doc "Inspect and validate universal types across documents, sections, code, and docstrings, and compact ASTs"
    :commands {"list" {:doc "List governed `def-type` schemas and `type-of` bindings"}
               "check" {:doc "Validate all bound targets against their universal type specs (exit 3 on violation)"}
               "compact" {:doc "Compact ASTs and infer structural schemas for paths (`--cluster` to group)"}}}
   {:name "declare"
    :doc "Evaluate declarations, inspect terms/propositions, resolve anchors, and generate views"
    :commands {"read" {:doc "Evaluate declarations and `(reading ...)` readers"}
               "add" {:doc "Append one declaration form to a `.clj` file"}
               "anchors" {:doc "Resolve `(at ...)` anchors against project files / git"}
               "terms" {:doc "List terms and dotted ancestors"}
               "about" {:doc "Query propositions by term, `--path`, or `--proposition ID`"}
               "members" {:doc "Expand `(files PATTERN)` against project paths"}
               "generate" {:doc "Run `(generated PATH RECIPE)` writers and detect orphans"}
               "preview" {:doc "Preview generated outputs without writing"}}}
   {:name "view"
    :doc "Export views drawn with a notation to the spec YAML specIR and sldb render"
    :commands {"export" {:doc "Write the specIR spec of a view (`--view NAME|EDN --notation ID [--out FILE]`)"}}}
   {:name "stores" :doc "Manage local content-addressed stores and git change sensing" :commands {}}
   {:name "models" :doc "Define, inspect, and evolve typed document models" :commands {}}
   {:name "graph" :doc "Query and analyze knowledge graphs (from `.kimun` store or governed declarations)" :commands {}}
   {:name "fields" :doc "Query and update typed fields" :commands {}}
   {:name "include" :doc "Check and materialize git-versioned include boundaries" :commands {}}
   {:name "doctor" :doc "Unified project diagnostics classifying expected, repairable, and error findings" :commands {}}
   {:name "code" :doc "Sandboxed read-only SDK Clojure Code Mode" :commands {}}
   {:name "serve" :doc "Expose Kimun CLI and DB surfaces over HTTP" :commands {}}
   {:name "mcp" :doc "Serve JSON-RPC Model Context Protocol tools over stdio" :commands {}}])

(defn project-root
  "Resolves project root from `cwd`: nearest ancestor containing `kimun/`, else
   the enclosing git repository root, else canonicalized `cwd`."
  [cwd]
  (let [abs (fs/real-path (fs/absolutize (or cwd ".")))
        with-kimun (->> (iterate fs/parent abs)
                        (take-while some?)
                        (filter #(fs/directory? (fs/path % project-dir)))
                        first)
        top (when-not with-kimun (some-> (git/repo-root abs) fs/real-path))]
    (or with-kimun top abs)))

(defn project-files
  "Sorted `*.clj` relative paths under `<root>/kimun/` (`[]` when absent), without those git
   ignores and `kimun.include.edn` does not mark `:generated`."
  [root]
  (let [dir (fs/path root project-dir)]
    (if (fs/directory? dir)
      (->> (fs/glob dir "**.clj")
           (filter fs/regular-file?)
           (map #(str/replace (str (fs/relativize root %)) "\\" "/"))
           sort
           (include/visible-files root))
      [])))

(defn project-sources
  "Reads `{:file rel :text ...}` entries for all `.clj` entries pinned via
   `kimun.lock.edn` (deduplicated against local files) and all `*.clj` under
   `<root>/kimun/`."
  [root]
  (let [local-rels (project-files root)
        local-reals (into #{}
                          (map (fn [f] (str (fs/real-path (fs/path root f)))))
                          local-rels)
        locked-items (->> (pkg-resolver/locked-clj-entries root)
                          (remove #(contains? local-reals (:real %))))]
    (into (mapv (fn [{:keys [abs rel]}]
                  {:file rel :text (slurp (str abs))})
                locked-items)
          (map (fn [f] {:file f :text (slurp (str (fs/path root f)))})
               local-rels))))

(defn project-reader
  "Returns `(fn [relative-path] text-or-nil)` safely scoped under `root`."
  [root]
  (fn [rel]
    (let [f (fs/path root rel)]
      (when (fs/regular-file? f)
        (slurp (str f))))))

(defn- walk-files
  "Non-hidden/project files relative to `root`, excluding `.git` and `.kimun`."
  [root]
  (->> (fs/glob root "**" {:hidden true})
       (remove #(or (fs/directory? %)
                    (re-find #"(^|/)(\.git|\.kimun)(/|$)" (str (fs/relativize root %)))))
       (map #(str/replace (str (fs/relativize root %)) "\\" "/"))
       sort
       vec))

(defn repo-files
  "Lists candidate project files using git tracked+untracked files and the ignored ones
   marked `:generated` when inside a repository, otherwise walking the directory tree."
  [root]
  (if-let [l (git/list-files root [".kimun"])]
    (vec (filter #(fs/regular-file? (fs/path root %)) (into l (include/generated-files root))))
    (walk-files root)))

(defn- ops-from-emitted
  "Converts emitted `(reading ...)` propositions into `:assert` transaction ops."
  [emitted]
  (mapv (fn [p]
          (cond-> {:op :assert
                   :r (:r p)
                   :a (:a p)
                   :b (:b p)
                   :context (:context p)
                   :at (:at p)
                   :how (:how p)
                   :by (:by p)}
            (:source p) (assoc :source (:source p))
            (:sources p) (assoc :sources (:sources p))))
        emitted))

(defn declaration-or-lock-path?
  "True when relative path `rel` is a governed `.clj` declaration, `kimun.edn`,
   or `kimun.lock.edn` whose change requires reloading project declarations."
  [rel]
  (let [norm (authoring/normalize-rel-path (str rel))]
    (or (and (str/starts-with? norm (str project-dir "/"))
             (str/ends-with? norm ".clj"))
        (= norm "kimun.lock.edn")
        (= norm "kimun.edn"))))

(defn- incremental-reading-ops
  "Runs compiled readers `rs` directly on `changed-vec` without re-scanning
   project declarations or opening the git-blob cache."
  [root rs gen-paths changed-vec]
  (let [{:keys [emitted errors]} (reading/run rs changed-vec {:read-now (project-reader root)
                                                             :exclude gen-paths})]
    {:ops (ops-from-emitted emitted)
     :reading-errors errors}))

(defn reading-assert-ops
  "Computes `:assert` transaction ops emitted by `(reading ...)` readers under `root`.
   When `file-paths` is supplied, limits inspection to those project paths.
   When `tolerant?` is true, isolates broken `.clj` declaration files instead of aborting.
   Optional `opts`: `{:eval-cache atom :reading-mem-cache atom}`."
  ([root sources] (reading-assert-ops root sources nil false {}))
  ([root sources file-paths] (reading-assert-ops root sources file-paths false {}))
  ([root sources file-paths tolerant?] (reading-assert-ops root sources file-paths tolerant? {}))
  ([root sources file-paths tolerant? opts]
   (when (seq sources)
     (let [eval-opts {:eval-cache (or (:eval-cache opts) declare/eval-cache*)}
           t-res (when tolerant? (declare/read-project-tolerant host/host sources eval-opts))
           results (if tolerant?
                     (:results t-res)
                     (declare/read-project host/host sources eval-opts))
           rs (declare/readers results)
           gen-paths (into #{} (map :path) (declare/recipes results))]
       (if (seq rs)
         (let [ps (if (some? file-paths) (vec file-paths) (repo-files root))]
           (if (seq ps)
             (let [rcache (reading-cache/open-cache root sources
                                                    (cond-> {}
                                                      (:reading-mem-cache opts) (assoc :mem-cache (:reading-mem-cache opts))
                                                      (:no-disk-write? opts) (assoc :no-disk-write? true)))
                   {:keys [emitted errors]} (reading/run rs ps {:read-now (project-reader root)
                                                               :exclude gen-paths
                                                               :cache (:cache-opt rcache)})
                   _ ((:flush! rcache))
                   ops (ops-from-emitted emitted)]
               {:ops ops
                :readers rs
                :exclude gen-paths
                :reading-errors errors
                :decl-errors (vec (:errors t-res))})
             {:ops [] :readers rs :exclude gen-paths :reading-errors [] :decl-errors (vec (:errors t-res))}))
         {:ops [] :readers [] :exclude gen-paths :reading-errors [] :decl-errors (vec (:errors t-res))})))))

(declare projection-post-db-fn)

(def ^:private projection-by-prefix
  "Prefix of the `:by` of every proposition a `def-projection` ingest emits."
  "projection ")

(defn- projection-prop?
  "True when proposition `p` was emitted by a `def-projection` ingest."
  [p]
  (and (= :observed (:how p))
       (string? (:by p))
       (str/starts-with? (:by p) projection-by-prefix)))

(defn- projection-props-by-file
  "Source file → set of the projection propositions of `db` read from it."
  [db]
  (reduce (fn [m p]
            (if (projection-prop? p)
              (update m (db/prop-source-file p) (fnil conj #{}) p)
              m))
          {}
          (:propositions db)))

(defn- refresh-all-projections
  "Re-ingests every linked projection document of `db` (unchanged clean ones come
   from the git-blob reading cache) and replaces its projection propositions.
   Returns `{:db :files :state-extra}`: `:files` are the source files whose
   projection propositions changed."
  [root sources db cache-opts]
  (let [before (projection-props-by-file db)
        stripped (db/transact db host/host [{:op :retract-by :how :observed :by-prefix projection-by-prefix}])
        {:keys [ops state-extra]} ((projection-post-db-fn root sources cache-opts) stripped)
        db' (if (seq ops) (db/transact stripped host/host ops) stripped)
        after (projection-props-by-file db')]
    {:db db'
     :files (into #{} (remove #(= (get before %) (get after %))) (into (set (keys before)) (keys after)))
     :state-extra state-extra
     :work {:projection-docs (count (:projection-linked state-extra))}}))

(defn- refresh-projections
  "Brings the projection propositions of `db` up to date after `changed` files
   were edited or added and `deleted` ones removed (their `:observed`
   propositions already retracted from `db`). A document's propositions depend
   only on its own text and on the project's `id → path` map, kept in the session
   (`state` `:projection-ids`, `:projection-linked`): when no linked document
   appeared or disappeared and the map is the same, only the changed linked
   documents are read. Otherwise (or without that state) every linked document is
   re-ingested. Returns `{:db :files :state-extra :work}`; `db` unchanged when it
   declares no projection. `:work` `{:projection-docs n :full-ingest reason}` says how
   many documents were read and, when all were, why: `:no-state`,
   `:linked-deleted`, `:linked-set-changed` or `:ids-changed` (nil: incremental)."
  [root sources db cache-opts state changed deleted]
  (let [old-ids (:projection-ids state)
        old-linked (:projection-linked state)]
    (cond
      (empty? (db/projections db))
      {:db db :files #{} :work {:projection-docs 0}}

      (or (nil? old-ids) (nil? old-linked))
      (assoc-in (refresh-all-projections root sources db cache-opts) [:work :full-ingest] :no-state)

      (some old-linked deleted)
      (assoc-in (refresh-all-projections root sources db cache-opts) [:work :full-ingest] :linked-deleted)

      :else
      (let [paths (vec (sort changed))
            {:keys [ops id->path linked findings]}
            (if (seq paths)
              ((projection-post-db-fn root sources (assoc cache-opts :paths paths :known-ids old-ids)) db)
              {:id->path old-ids :linked #{}})
            same-linked? (every? #(= (contains? old-linked %) (contains? linked %)) paths)]
        (if-not (and same-linked? (= id->path old-ids))
          (assoc-in (refresh-all-projections root sources db cache-opts)
                    [:work :full-ingest] (if same-linked? :ids-changed :linked-set-changed))
          (let [reread (set paths)]
            {:db (if (seq ops) (db/transact db host/host ops) db)
             :work {:projection-docs (count linked)}
             :files linked
             :state-extra {:projection-report
                           (-> (:projection-report state)
                               (update :findings #(vec (concat (remove (comp reread :path) %) findings))))}}))))))

(defn apply-incremental-files!
  "The one incremental sync of project files into a live `session`: retracts the
   `:observed` propositions of `retract-set`, re-reads `changed-vec` with the
   cached compiled readers in `readers-cache` (small batches) or the declared
   ones, and, when the project declares `def-projection`s, re-ingests the linked
   documents and replaces the projection propositions. Declarations are not
   re-evaluated. The engine gets an exact per-file delta: every file whose
   propositions may differ is retracted and its propositions in `db-after` sent.
   `:activity-fn` `(fn [touched delta-db])` builds the `prov:Activity` of the delta
   and `:watermark` is stored with it. Returns `{:db-after :delta-db :touched
   :reading-errors :work}`; `:work` `{:files-read :retracted :projection-docs
   :full-ingest :touched}` is also kept in the session state as `:last-sync`, so
   a fall back to reading everything is visible (`:full-ingest` names why)."
  [root session retract-set changed-vec {:keys [sources readers-cache tol? cache-opts activity-fn watermark]}]
  (let [db0 (session/file-db session)
        retract-set (set retract-set)
        db-retracted (db/retract-source-files db0 retract-set)
        cached-rs (when readers-cache @readers-cache)
        rdata (when (seq changed-vec)
                (if (and cached-rs (<= (count changed-vec) 8))
                  (incremental-reading-ops root (:readers cached-rs) (:exclude cached-rs) changed-vec)
                  (let [srcs (or sources (project-sources root))
                        res (reading-assert-ops root srcs changed-vec tol? (or cache-opts {}))]
                    (when (and readers-cache res)
                      (reset! readers-cache {:readers (:readers res) :exclude (:exclude res)}))
                    res)))
        delta-ops (vec (:ops rdata))
        db-read (if (seq delta-ops)
                  (db/transact db-retracted host/host delta-ops)
                  db-retracted)
        {db-after :db proj-files :files state-extra :state-extra proj-work :work}
        (refresh-projections root (or sources (project-sources root)) db-read (or cache-opts {})
                             @(:state session) (set changed-vec) (remove (set changed-vec) retract-set))
        touched (into retract-set proj-files)
        kept (if (= retract-set touched)
               db-retracted
               (db/retract-source-files db0 touched))
        delta-props (filterv #(contains? touched (db/prop-source-file %)) (:propositions db-after))
        work (merge {:files-read (count changed-vec)
                     :retracted (count retract-set)
                     :touched (count touched)}
                    proj-work)
        delta-db (when (seq delta-props)
                   (assoc db-after
                          :propositions delta-props
                          :prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) delta-props)))]
    (swap! (:state session) merge state-extra {:last-sync work})
    {:db-after (session/apply-incremental! session db-after
                                           (cond-> {:retract-sources touched
                                                    :delta-db delta-db
                                                    :seq-offset (count (:propositions kept))}
                                             activity-fn (assoc :activity (activity-fn touched delta-db))
                                             watermark (assoc :watermark watermark)))
     :delta-db delta-db
     :touched touched
     :reading-errors (vec (:reading-errors rdata))
     :work work}))

(defn projection-post-db-fn
  "Returns a `:post-db-fn` callback for `session/open` and `session/reload!`
   that ingests linked projection documents when `def-projection` specs exist,
   reusing git-blob cache when available. `opts` `:paths` limits the ingest to
   those files and `:known-ids` gives the `id → path` of the rest. The result
   carries `:id->path`, `:linked` and `:findings`; its `:state-extra` keeps the
   first two in the session (`:projection-ids`, `:projection-linked`)."
  ([root] (projection-post-db-fn root nil {}))
  ([root sources] (projection-post-db-fn root sources {}))
  ([root sources opts]
   (fn [db]
     (when (seq (db/projections db))
       (let [rcache (when sources
                      (reading-cache/open-cache root sources
                                                (cond-> {}
                                                  (:reading-mem-cache opts) (assoc :mem-cache (:reading-mem-cache opts))
                                                  (:no-disk-write? opts) (assoc :no-disk-write? true))))
             ing (typed-document/ingest-project db (or (:paths opts) (repo-files root)) (project-reader root)
                                            (cond-> {:roundtrip? false}
                                              (:known-ids opts) (assoc :known-ids (:known-ids opts))
                                              (:cache-opt rcache) (assoc :cache (:cache-opt rcache))))]
         (when rcache ((:flush! rcache)))
         {:ops (:ops ing)
          :id->path (:id->path ing)
          :linked (:linked ing)
          :findings (:findings ing)
          :state-extra {:projection-report (dissoc ing :ops :docs :id->path :linked)
                        :projection-ids (:id->path ing)
                        :projection-linked (:linked ing)}})))))

(def ^:private default-engine
  "Where a session keeps its db when nothing says."
  :database)

(defn database-dir
  "Where the database of the project at `root` is kept (`host/project-cache-dir`)."
  [root]
  (host/project-cache-dir root {} "database"))

(defn branch
  "The name of the database: the git branch of `root`, `main` without one."
  [root]
  (let [{:keys [exit out]} (git/run root ["symbolic-ref" "--short" "-q" "HEAD"])]
    (if (and (zero? exit) (not (str/blank? out))) (str/trim out) "main")))

(defn- resolve-engine-choice
  "The engine `opts` asks for (`:memory`, `:engine`): `{:kind :memory}`,
   `{:kind :database :dir d}` or `{:engine-obj e :kind k}`."
  [root opts]
  (let [raw-eng (:engine opts)
        chosen (fn [kind dir] (if (= :memory kind) {:kind :memory} {:kind kind :dir (or dir (database-dir root))}))]
    (cond
      (satisfies? engine/EngineStore raw-eng)
      {:engine-obj raw-eng
       :kind (engine/engine-kind raw-eng)}

      (or (keyword? raw-eng) (and (string? raw-eng) (not (str/blank? raw-eng))))
      (let [ename (if (keyword? raw-eng) (name raw-eng) (str/trim (str raw-eng)))
            ekey (keyword (str/lower-case ename))]
        (case ekey
          :memory (chosen :memory nil)
          :database (chosen :database nil)
          :auto (chosen default-engine nil)
          (let [cfgs (engine/load-engine-configs)
                cfg (or (get cfgs ekey) (get cfgs ename))]
            (if (#{:database :memory} (:kind cfg))
              (chosen (:kind cfg) (:dir cfg))
              (err/raise :engine/unsupported
                         (if cfg
                           (str "Engine `" ename "` has kind " (:kind cfg) " with no runtime adapter registered in this build")
                           (str "Unknown engine `" ename "`. Use memory, database, auto, or configure ~/.config/kimun/engines.edn"))
                         {:engine ename :config cfg})))))

      (:memory opts)
      (chosen :memory nil)

      :else
      (chosen default-engine nil))))

(defn- database-engine
  "`{:engine e}` over the database at `dir`, or `{:warning w}` when another process
   holds it: that session works in memory, without waiting."
  [root dir]
  (try
    {:engine (engine/make-database-engine {:dir dir :branch (branch root) :host host/host})}
    (catch clojure.lang.ExceptionInfo e
      (if (= :database/locked (:type (ex-data e)))
        (let [w (str "working in memory: " (ex-message e))]
          (binding [*out* *err*] (println (str "kimun: " w)))
          {:warning w})
        (throw e)))))

(defn- open-stored-session!
  "Opens a session over the database engine `eng`, comparing the current
   git-blob watermark against the stored watermark to short-circuit on `:noop`,
   update only changed/deleted files on `:incremental-files`, or perform a full
   `:rebuild`."
  [root sources eng opts session-box base-opts]
    (try
      (let [all-files (repo-files root)
            new-wm (watermark/compute host/host root sources all-files)
            old-wm (engine/read-watermark eng)
            diff (watermark/diff old-wm new-wm)
            mode (:mode diff)
            tol? (boolean (:tolerant? base-opts))
            hdb (when (not= :rebuild mode) (engine/hydrate-db eng))]
        (cond
          (and (= :noop mode) hdb)
          (let [s (session/open (assoc base-opts
                                       :engine eng
                                       :sources sources
                                       :hydrated-db hdb
                                       :skip-sync? true
                                       :state-extra {:engine-mode :noop
                                                     :watermark new-wm}))]
            (reset! session-box s)
            {:root root
             :reading-errors []
             :declaration-errors (:declaration-errors (session/snapshot s))
             :session s})

          (and (= :incremental-files mode) hdb)
          (let [retract-set (into (:deleted-files diff) (:changed-files diff))
                changed-vec (vec (sort (:changed-files diff)))
                db-retracted (db/retract-source-files hdb retract-set)
                cache-opts (assoc (select-keys opts [:eval-cache :reading-mem-cache]) :no-disk-write? true)
                rdata (when (seq changed-vec)
                        (reading-assert-ops root sources changed-vec tol? cache-opts))
                rcache (when (and (seq changed-vec) (seq (db/projections db-retracted)))
                         (reading-cache/open-cache root sources
                                                   (cond-> {:no-disk-write? true}
                                                     (:reading-mem-cache opts) (assoc :mem-cache (:reading-mem-cache opts)))))
                ing (when (and (seq changed-vec) (seq (db/projections db-retracted)))
                      (typed-document/ingest-project db-retracted changed-vec (project-reader root)
                                                 (cond-> {:roundtrip? false}
                                                   (:cache-opt rcache) (assoc :cache (:cache-opt rcache)))))
                _ (when rcache ((:flush! rcache)))
                delta-ops (vec (concat (:ops rdata) (:ops ing)))
                db-after (db/transact db-retracted host/host delta-ops)
                delta-seed (assoc (db/empty-db) :relations (:relations db-retracted))
                delta-db (db/transact delta-seed host/host delta-ops)
                activity (watermark/prov-activity host/host
                                               {:actor (or (:actor opts) "kimun")
                                                :retract-sources retract-set
                                                :asserted-ids (mapv :id (:propositions delta-db))
                                                :used-hashes (select-keys (:files new-wm) (vec retract-set))})
                _ (engine/apply-delta! eng {:retract-sources retract-set
                                            :db-after db-after
                                            :delta-db delta-db
                                            :activity activity
                                            :watermark new-wm
                                            :seq-offset (count (:propositions db-retracted))})
                state-extra (cond-> {:engine-mode :incremental-files
                                     :changed-files changed-vec
                                     :deleted-files (vec (sort (:deleted-files diff)))
                                     :watermark new-wm}
                              ing (assoc :projection-report (dissoc ing :ops :docs)))
                s (session/open (assoc base-opts
                                       :engine eng
                                       :sources sources
                                       :hydrated-db db-after
                                       :skip-sync? true
                                       :state-extra state-extra))]
            (reset! session-box s)
            {:root root
             :reading-errors (vec (or (:reading-errors rdata) []))
             :declaration-errors (:declaration-errors (session/snapshot s))
             :session s})

          :else
          (let [cache-opts (assoc (select-keys opts [:eval-cache :reading-mem-cache]) :no-disk-write? true)
                rdata (reading-assert-ops root sources all-files tol? cache-opts)
                s (session/open (assoc base-opts
                                       :engine eng
                                       :sources sources
                                       :post-source-ops (:ops rdata)
                                       :post-db-fn (projection-post-db-fn root sources cache-opts)
                                       :watermark new-wm
                                       :state-extra {:engine-mode :rebuild
                                                     :watermark new-wm}))]
            (reset! session-box s)
            {:root root
             :reading-errors (vec (or (:reading-errors rdata) []))
             :declaration-errors (:declaration-errors (session/snapshot s))
             :session s})))
      (catch Throwable t
        (try (engine/close-engine! eng) (catch Throwable _ nil))
        (throw t))))

(defn open-project-session
  "Opens a live `kimun.lib.session.session` loaded with `base-plugins`, all governed
   declarations and plugins under `<root>/kimun/`, `(reading ...)` facts
   (unless `:no-reading` option is set), and the SDK functions `:sdk` builds: the
   function `kimun.sdk.interface/compose` answers for the groups the caller offers
   (none without it). Keeps the db also in the project's database (`database-dir`),
   one per git branch, written after the call answers, and reopens it reading only
   what changed. Works in memory with `:memory`, with `:no-reading`, and when
   another process holds the database (said in `:warnings`)."
  ([cwd] (open-project-session cwd {}))
  ([cwd opts]
   (let [root (project-root cwd)
         sources (project-sources root)
         {:keys [engine-obj dir]} (resolve-engine-choice root opts)
         allow-writes? (not (:read-only opts))
         tol? (boolean (or (:tolerant? opts) (:tolerant opts)))
         cache-opts (select-keys opts [:eval-cache :reading-mem-cache])
         post-db-fn (when-not (:no-reading opts)
                      (projection-post-db-fn root sources cache-opts))
         session-box (atom nil)
         readers-cache (or (:readers-cache-atom opts) (atom nil))
         synced-files (or (:synced-files-atom opts) (atom #{}))
         full-reload! (fn []
                        (when-let [s @session-box]
                          (let [srcs (project-sources root)
                                rdata (when-not (:no-reading opts)
                                        (reading-assert-ops root srcs nil tol? cache-opts))]
                            (when rdata
                              (reset! readers-cache {:readers (:readers rdata) :exclude (:exclude rdata)}))
                            (reset! synced-files #{})
                            (session/reload! s {:sources srcs
                                                :post-source-ops (:ops rdata)
                                                :post-db-fn (projection-post-db-fn root srcs cache-opts)
                                                :tolerant? tol?}))))
         reload-fn (fn
                     ([] (full-reload!))
                     ([changed-paths]
                      (let [paths (->> (if (string? changed-paths) [changed-paths] changed-paths)
                                       (remove nil?)
                                       (map #(authoring/normalize-rel-path (str %)))
                                       distinct
                                       vec)
                            s @session-box]
                        (if (and s
                                 (seq paths)
                                 (not (:no-reading opts))
                                 (every? #(not (declaration-or-lock-path? %)) paths))
                          (do
                            (apply-incremental-files! root s (set paths) paths
                                                      {:readers-cache readers-cache
                                                       :tol? tol?
                                                       :cache-opts cache-opts})
                            (swap! synced-files into paths)
                            (db/summary (:db (session/snapshot s))))
                          (full-reload!)))))
         extra-fns (when-let [sdk (:sdk opts)]
                     (sdk {:root root
                           :session-box session-box
                           :allow-writes? allow-writes?
                           :reload-fn reload-fn
                           :cache-opts cache-opts}))
         base-opts {:host host/host
                    :root (str root)
                    :base-plugins base-plugins
                    :extra-fns extra-fns
                    :allow-writes? allow-writes?
                    :tolerant? tol?}]
     (let [{:keys [engine warning]} (when (and dir (not (:no-reading opts)))
                                      (database-engine root dir))
           info
           (if engine
             (open-stored-session! root sources engine opts session-box base-opts)
             (let [reading-data (when-not (:no-reading opts)
                                  (reading-assert-ops root sources nil tol? cache-opts))
                   _ (when reading-data
                       (reset! readers-cache {:readers (:readers reading-data) :exclude (:exclude reading-data)}))
                   session (session/open (cond-> (assoc base-opts
                                                        :sources sources
                                                        :post-source-ops (:ops reading-data)
                                                        :post-db-fn post-db-fn)
                                           engine-obj (assoc :engine engine-obj)))]
               (reset! session-box session)
               {:root root
                :reading-errors (vec (or (:reading-errors reading-data) []))
                :declaration-errors (:declaration-errors (session/snapshot session))
                :session session}))
           warnings (if warning [warning] [])]
       (assoc info
              :warnings warnings
              :readers-cache readers-cache
              :synced-files synced-files)))))

(defn with-project-session
  "Opens a project session via `open-project-session`, invokes `(f info)`, and
   guarantees `session/close!` in `finally`."
  [cwd opts f]
  (let [info (open-project-session cwd opts)]
    (try
      (f info)
      (finally
        (session/close! (:session info))))))

(defn has-project-sources?
  "True when `root` has local `kimun/**/*.clj` files or `.clj` entries pinned via `kimun.lock.edn`."
  [root]
  (boolean (or (seq (project-files root))
               (seq (pkg-resolver/locked-clj-entries root)))))

(defn warnings
  "The warnings of the open session `info`, with what its engine could not store up
   to now."
  [{:keys [session] :as info}]
  (vec (distinct (concat (:warnings info)
                         (some-> (:engine @(:state session)) engine/engine-warnings)))))

(defn session-backend
  "Returns keyword `:database`, `:memory`, or active engine kind describing
   the session DB."
  [session]
  (if-let [eng (:engine @(:state session))]
    (engine/engine-kind eng)
    :memory))

(defn eval-ro
  "Opens a read-only in-memory project session at `root`, evaluates `forms`, and
   returns the vector of unwrapped `:value`s. `sdk` is the SDK of the session."
  [sdk root & forms]
  (with-project-session
   (str root)
   {:memory true :read-only true :sdk sdk}
   (fn [{:keys [session]}]
     (mapv #(:value (session/eval! session %)) forms))))

(defn eval-rw
  "Like `eval-ro` but writable: opens a project session at `root` that may write
   (through the SDK writers, the activity log), evaluates `forms`, returns their
   unwrapped `:value`s."
  [sdk root & forms]
  (with-project-session
   (str root)
   {:memory true :sdk sdk}
   (fn [{:keys [session]}]
     (mapv #(:value (session/eval! session %)) forms))))
