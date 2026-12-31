(ns kimun.project-session.core
  "Opening the session of a project: its declarations, readers and projections, over the
   project's database or in memory, and keeping it current when files change."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.document-editor.interface.document-editor :as authoring]
            [kimun.declaration.interface :as declare]
            [kimun.source-reading.interface.reading :as reading]
            [kimun.source-reading.interface.cache :as reading-cache]
            [kimun.graph.interface.db :as db]
            [kimun.typed-document.interface :as typed-document]
            [kimun.pkg.interface.resolver :as pkg-resolver]
            [kimun.host.interface :as host]
            [kimun.git.interface :as git]
            [kimun.envelope.interface :as envelope]
            [clojure.edn :as edn]
            [kimun.project-root.interface :as roots]
            [kimun.include.interface :as include]
            [kimun.graph-store.interface :as graph-store]
            [kimun.proposition.interface :as props]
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
   {:name "doctor" :doc "Diagnose the installation, in any directory: version, pod, Python of the rule engine, local database, resident, and whether a project is here" :commands {}}
   {:name "code" :doc "Sandboxed read-only SDK Clojure Code Mode" :commands {}}
   {:name "serve" :doc "Expose Kimun CLI and DB surfaces over HTTP" :commands {}}
   {:name "mcp" :doc "Serve JSON-RPC Model Context Protocol tools over stdio" :commands {}}])

(defn project-root
  "The root of the project of `cwd` (`kimun.project-root.interface/project-root`), as a path."
  [cwd]
  (fs/path (roots/project-root cwd)))

(defn project-files
  "Sorted `*.clj` relative paths under `<root>/kimun/` (`[]` when absent), without those git
   ignores and `kimun.include.edn` does not mark `:generated`."
  [root]
  (let [dir (roots/declarations-dir root)]
    (if dir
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

(def ^:dynamic *read*
  "An atom `{path text}` with what `project-reader` has read, nil outside `reading-once`."
  nil)

(defn project-reader
  "Returns `(fn [relative-path] text-or-nil)` safely scoped under `root`."
  [root]
  (let [read (fn [rel]
               (if (include/source-named? root rel)
                 (include/read-source-file root rel)
                 (let [f (fs/path root rel)]
                   (when (and (fs/regular-file? f) (not (authoring/link-into-protected? root rel)))
                     (try (slurp (str f))
                          (catch java.io.IOException _ nil))))))]
    (fn [rel]
      (if-let [seen *read*]
        (if (contains? @seen rel)
          (get @seen rel)
          (let [text (read rel)]
            (swap! seen assoc rel text)
            text))
        (read rel)))))

(defmacro ^:private reading-once
  "Runs `body` reading each file once, so that readers, projections and the watermark
   see the same content."
  [& body]
  `(binding [*read* (atom {})] ~@body))

(defn- locked-watch-files
  "The files of each `kimun.lock.edn` package of `root` (`pkg-resolver/locked-package-files`),
   inside or outside the tree, as `{:rel :abs}`: what the stat signature must watch besides
   the walk of the project."
  [root]
  (pkg-resolver/locked-package-files root))

(defn- stat-sig-of
  "The stat signature of `root` taken now, over the lock files and the current ignored set:
   what a session opening or reloading from disk keeps."
  [root]
  (watermark/stat-signature root (locked-watch-files root) (watermark/ignored-skip-set root)))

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
   marked `:generated` when inside a repository, otherwise walking the directory tree —
   plus the `@name/rel…` files of the `:sources` folders `kimun.include.edn` declares
   (read-only)."
  [root]
  (vec (sort (into (remove #(authoring/link-into-protected? root %)
                           (if-let [l (git/list-files root [".kimun"])]
                             (filter #(fs/regular-file? (fs/path root %)) (into l (include/generated-files root)))
                             (walk-files root)))
                   (include/source-files root)))))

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
   `kimun.lock.edn` or `kimun.include.edn` whose change requires reloading project
   declarations."
  [rel]
  (let [norm (authoring/normalize-rel-path (str rel))]
    (or (and (str/starts-with? norm (str project-dir "/"))
             (str/ends-with? norm ".clj"))
        (= norm "kimun.lock.edn")
        (= norm "kimun.include.edn")
        (= norm "kimun.edn"))))

(defn- file-stat-2
  "`[mtime-ms len]` of `rel` under `root`, or `:deleted` when it is no longer a
   readable file: the content mark kept in `:synced-files` for a file the session
   has applied."
  [root rel]
  (let [f (include/file-of root rel)]
    (if (and (.isFile f) (.canRead f))
      [(fs/file-time->millis (fs/last-modified-time f)) (fs/size f)]
      :deleted)))


(defn- stat-differ
  "The paths whose stat entry differs between the signatures `old-sig` and `new-sig`:
   edited, added or deleted."
  [old-sig new-sig]
  (let [o (:stats old-sig)
        n (:stats new-sig)]
    (into #{}
          (comp (distinct) (filter (fn [rel] (not= (get o rel) (get n rel)))))
          (concat (keys o) (keys n)))))

(defn- ignore-rule-path?
  "True when `rel` is one of git's ignore rules (watched, so their change is never an
   ordinary file edit): a `.gitignore`, or the `info/exclude` of a repository."
  [rel]
  (or (= ".gitignore" rel)
      (str/ends-with? rel "/.gitignore")
      (= ".git/info/exclude" rel)
      (str/ends-with? rel "/.git/info/exclude")))

(defn- plain-edit?
  "True when `rel` is an ordinary existing file that the watermark `kept` already has and
   that is neither a declaration/lock/include path nor an ignore rule: only its stat
   changed, so its entry can be recomputed without asking git (a new file, a deletion, a
   declaration, lock, include or rule needs git)."
  [kept new-sig rel]
  (and (contains? (:files kept) rel)
       (contains? (:stats new-sig) rel)
       (not (declaration-or-lock-path? rel))
       (not (ignore-rule-path? rel))))

(defn- incremental-reading-ops
  "Runs compiled readers `rs` directly on `changed-vec` without re-scanning
   project declarations or opening the git-blob cache."
  [root rs gen-paths changed-vec]
  (let [{:keys [emitted errors]} (reading/run rs changed-vec {:read-now (project-reader root)
                                                             :exclude gen-paths
                                                             :declared-sources (include/source-info root)})]
    {:ops (ops-from-emitted emitted)
     :reading-errors errors}))

(defn- reading-files-of
  "Per reading of the readers `rs` the files its pattern matched over `paths`, as
   `{:pattern :at :context :matched [path…]}` (`:matched` over `paths` only, so with a
   partial `paths` it is the ones of those that match)."
  [rs paths exclude]
  (mapv (fn [r]
          (assoc (select-keys r [:pattern :at :context])
                 :matched (vec (reading/matched-files r paths exclude))))
        rs))

(defn reading-assert-ops
  "Computes `:assert` transaction ops emitted by `(reading ...)` readers under `root`.
   When `file-paths` is supplied, limits inspection to those project paths.
   When `tolerant?` is true, isolates broken `.clj` declaration files instead of aborting.
   Optional `opts`: `{:eval-cache atom :reading-mem-cache atom}`. The answer also carries
   `:reading-files`, the per-reading files each pattern matched over the paths inspected."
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
                                                               :declared-sources (include/source-info root)
                                                               :cache (:cache-opt rcache)})
                   _ ((:flush! rcache))
                   ops (ops-from-emitted emitted)]
               {:ops ops
                :readers rs
                :exclude gen-paths
                :reading-errors errors
                :reading-files (reading-files-of rs ps gen-paths)
                :decl-errors (vec (:errors t-res))})
             {:ops [] :readers rs :exclude gen-paths :reading-errors []
              :reading-files (reading-files-of rs ps gen-paths) :decl-errors (vec (:errors t-res))}))
         {:ops [] :readers [] :exclude gen-paths :reading-errors [] :reading-files []
          :decl-errors (vec (:errors t-res))})))))

(declare projection-post-db-fn database-dir branch)

(defn- problems-file-of
  "Where the problems of the documents of the database of `root` are kept."
  [root]
  (fs/path (database-dir root) (str "problems-" (str/replace (branch root) #"[^\w.-]" "_") ".edn")))

(defn- state-of
  "What tells apart the state of the database that keeps the watermark `wm`."
  [wm]
  (select-keys wm [:merkle-root :decl-fp]))

(defn- save-problems!
  "Keeps next to the database what `session` knows of documents with problems and of the
   files each reading matched, and the state of the database it goes with: a later session
   opened from it reads no document that did not change, runs no declaration to know them
   and answers what each reading reached. `:reading-files` stays nil when it is not known."
  [root session]
  (when (= :database (session/backend-kind session))
    (let [{:keys [watermark reading-rows reader-patterns reading-files projection-report problems-file]}
          (session/remembered session)
          file (or problems-file (problems-file-of root))
          tmp (str file ".tmp-" (System/nanoTime))]
      (try (fs/create-dirs (fs/parent file))
           (spit tmp (pr-str {:state (state-of watermark)
                              :reading (vec reading-rows)
                              :reader-patterns reader-patterns
                              :reading-files (some-> reading-files vec)
                              :findings (vec (:findings projection-report))}))
           (fs/move tmp file {:atomic-move true :replace-existing true})
           ;; a file left behind goes with a state the database may no longer have
           (catch Exception _
             (fs/delete-if-exists tmp)
             (fs/delete-if-exists file))))))

(defn- saved-problems
  "`{:reading rows :reader-patterns patterns :reading-files rows :findings findings}` as
   `save-problems!` left them for the database that keeps the watermark `wm`, nil when
   unknown: the process may have died between writing one and the other."
  [root wm]
  (try (let [saved (edn/read-string (slurp (str (problems-file-of root))))]
         (when (= (:state saved) (state-of wm)) saved))
       (catch Exception _ nil)))

(defn keep-reading-state!
  "Keeps in `session` what the readers of `rdata` (`reading-assert-ops`) did: the rows of
   the documents they could not read (`:reading-errors`, as `:reading-rows`) and, per
   reading, the files its pattern matched (`:reading-files`), and saves both with the
   database. Without `rdata` (`:no-reading`) only the rows are kept, empty: no reading
   happened, so no reading is known."
  [root session rdata]
  (session/remember! session (cond-> {:reading-rows (vec (:reading-errors rdata))}
                                rdata (assoc :reading-files (vec (:reading-files rdata))))
                     (:last-sync (session/remembered session)))
  (save-problems! root session))

(defn- merge-reading-files
  "The remembered `:reading-files` `rows` after `changed` files were read again and
   `deleted` ones are gone: a file matches the pattern of its path, so the deleted leave
   and the changed that match join. `readers` (the compiled readers, nil when none is
   known) and `exclude` say which of `changed` each pattern reaches. Nil stays nil: what
   is not known is not invented."
  [rows readers exclude changed deleted]
  (when rows
    (let [gone (set deleted)
          reader-of (into {} (map (juxt :pattern identity)) readers)]
      (mapv (fn [{:keys [pattern matched] :as row}]
              (let [newly (if-let [r (get reader-of pattern)]
                            (reading/matched-files r changed exclude)
                            [])]
                (assoc row :matched (vec (sort (distinct (into (remove gone matched) newly)))))))
            rows))))

(defn projection-problems
  "The rows `{:path :field :type :message}` of the documents the projections of `session`
   could not read whole. A document without frontmatter is not one of them."
  [session]
  (into []
        (comp (remove :no-frontmatter)
              (map (fn [{:keys [code path field message]}]
                     (cond-> {:path path :type code :message message}
                       field (assoc :field field)))))
        (:findings (:projection-report (session/remembered session)))))

(defn- problem-line
  "One warning saying how many documents of `session` have problems, nil when none has."
  [session]
  (let [paths (into #{} (map :path) (concat (:reading-rows (session/remembered session))
                                             (projection-problems session)))]
    (when (seq paths)
      (str (count paths) (if (next paths) " documents have problems" " document has problems")
           " and the faulty parts were left out; see `kimun declare read` (reading-errors)"))))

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

(defn- reads-fn
  "`(fn [by path])` for `db/retract-source-files`: whether the reader of `readers` that
   signs what it emits with `by` (`declare/reading-by`) reads `path`, nil for a `by` no
   reader of them signs with. Nil without readers: then nothing is known."
  [readers]
  (when (seq readers)
    (let [by-name (group-by declare/reading-by readers)
          reads (memoize (fn [by path]
                           (when-let [rs (get by-name by)]
                             (boolean (some #(seq (props/members (:pattern %) [path])) rs)))))]
      reads)))

(defn- reader-patterns
  "The file patterns of the readers of `rdata` (`reading-assert-ops`)."
  [rdata]
  (vec (keep :pattern (:readers rdata))))

(defn remember-readers!
  "Keeps in `readers-cache` the compiled readers of `rdata` (`reading-assert-ops`),
   none when it has none: a nil cache means they are not known, never that the
   project declares no reader. A session opened with nothing changed keeps only
   `{:patterns [..]}`, the files they read."
  [readers-cache rdata]
  (when readers-cache
    (reset! readers-cache {:readers (vec (:readers rdata)) :exclude (:exclude rdata)})))

(defn reload-from-disk!
  "Reloads the live `session` of `root` from `sources` and every document: the db is
   stored with the watermark of what was read, and the problems with it. `opts`:
   `:no-reading`, `:tol?`, `:cache-opts`, `:readers-cache`. Returns what
   `reading-assert-ops` answered, nil with `:no-reading`."
  [root session sources {:keys [no-reading tol? cache-opts readers-cache]}]
  (reading-once
   (let [;; taken before reading, so a file that changes meanwhile looks changed to
         ;; the next refresh! instead of already read
         sig (when-not no-reading
               (stat-sig-of root))
         before (when-not no-reading
                  (watermark/compute host/host root sources (repo-files root)))
         rdata (when-not no-reading
                 (reading-assert-ops root sources nil tol? cache-opts))]
     (when-not no-reading
       (remember-readers! readers-cache rdata)
       (session/remember! session {:reader-patterns (reader-patterns rdata)}
                          (:last-sync (session/remembered session))))
     (session/reload! session (cond-> {:sources sources
                                       :post-source-ops (:ops rdata)
                                       :post-db-fn (when-not no-reading
                                                     (projection-post-db-fn root sources cache-opts))
                                       :tolerant? tol?}
                                before (assoc :watermark #(watermark/as-read host/host before @*read*))))
     (keep-reading-state! root session rdata)
     (when sig
       (session/remember! session {:stat-sig sig} (:last-sync (session/remembered session))))
     rdata)))

(defn apply-incremental-files!
  "The one incremental sync of project files into a live `session`: retracts the
   `:observed` propositions of `retract-set`, re-reads `changed-vec` with the
   cached compiled readers in `readers-cache` (small batches) or the declared
   ones, and, when the project declares `def-projection`s, re-ingests the linked
   documents and replaces the projection propositions. Declarations are not
   re-evaluated. The engine gets an exact per-file delta: every file whose
   propositions may differ is retracted and its propositions in `db-after` sent.
   `:activity-fn` `(fn [touched delta-db])` builds the `prov:Activity` of the delta.
   The watermark the session keeps is brought up to date with the files read, and
   stored with the delta. Returns `{:db-after :delta-db :touched
   :reading-errors :work}`; `:work` `{:files-read :retracted :projection-docs
   :full-ingest :touched}` is also kept in the session state as `:last-sync`, so
   a fall back to reading everything is visible (`:full-ingest` names why)."
  [root session retract-set changed-vec {:keys [sources readers-cache tol? cache-opts activity-fn]}]
  (reading-once
  (let [kept-wm (:watermark (session/remembered session))
        ;; retracted and not read again: no longer a file of the project
        deleted (remove (set changed-vec) retract-set)
        before (when kept-wm
                 (watermark/observe host/host root kept-wm changed-vec deleted))
        db0 (session/file-db session)
        retract-set (set retract-set)
        cached-rs (when readers-cache @readers-cache)
        rdata (when (seq changed-vec)
                (if (and (:readers cached-rs) (<= (count changed-vec) 8))
                  (incremental-reading-ops root (:readers cached-rs) (:exclude cached-rs) changed-vec)
                  (let [srcs (or sources (project-sources root))
                        res (reading-assert-ops root srcs changed-vec tol? (or cache-opts {}))]
                    (remember-readers! readers-cache res)
                    res)))
        ;; a statement another file still says loses the places the readers of the
        ;; retracted files wrote it at, when the readers are known
        db-retracted (db/retract-source-files db0 retract-set
                                              (reads-fn (or (:readers rdata) (:readers cached-rs))))
        delta-ops (vec (:ops rdata))
        db-read (if (seq delta-ops)
                  (db/transact db-retracted host/host delta-ops)
                  db-retracted)
        {db-after :db proj-files :files state-extra :state-extra proj-work :work}
        (refresh-projections root (or sources (project-sources root)) db-read (or cache-opts {})
                             (session/remembered session) (set changed-vec) (remove (set changed-vec) retract-set))
        ;; what a changed file shares with another now belongs to that other one
        inherited (let [was (into #{} (comp (filter #(contains? retract-set (db/prop-source-file %))) (map :id))
                                  (:propositions db0))]
                    (into #{} (comp (filter #(was (:id %))) (keep db/prop-source-file))
                          (:propositions db-retracted)))
        touched (-> retract-set (into proj-files) (into inherited))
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
                          :prop-index (into {} (map-indexed (fn [i p] [(:id p) i])) delta-props)))
        mark (when before (watermark/as-read host/host before @*read*))]
    (session/remember! session
                       (assoc (cond-> state-extra mark (assoc :watermark mark))
                              :reading-rows
                              (into (into [] (remove (comp (into retract-set changed-vec) :path))
                                          (:reading-rows (session/remembered session)))
                                    (:reading-errors rdata))
                              :reading-files
                              (merge-reading-files (:reading-files (session/remembered session))
                                                   (or (:readers rdata) (:readers cached-rs))
                                                   (or (:exclude rdata) (:exclude cached-rs))
                                                   changed-vec deleted))
                       work)
    {:db-after (session/apply-incremental! session db-after
                                           (cond-> {:retract-sources touched
                                                    :delta-db delta-db
                                                    :seq-offset (count (:propositions kept))}
                                             activity-fn (assoc :activity (activity-fn touched delta-db))
                                             mark (assoc :watermark mark)))
     :delta-db delta-db
     :touched touched
     :reading-errors (vec (:reading-errors rdata))
     :work (do (save-problems! root session) work)})))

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

(defn database-dir
  "Where the database of the project at `root` is kept (`host/project-cache-dir`)."
  [root]
  (host/project-cache-dir root {} "database"))

(defn branch
  "The name of the database: the git branch of `root`, `main` without one."
  [root]
  (let [{:keys [exit out]} (git/run root ["symbolic-ref" "--short" "-q" "HEAD"])]
    (if (and (zero? exit) (not (str/blank? out))) (str/trim out) "main")))

(defn- database-choice
  "The directory of the database `opts` asks to keep the session in (`:memory`,
   `:engine` memory, database or auto; database when nothing says), or nil for
   memory."
  [root {:keys [engine memory]}]
  (let [asked (cond
                (and engine (not (str/blank? (name engine)))) (str/trim (name engine))
                memory "memory")]
    (case (some-> asked str/lower-case)
      "memory" nil
      (nil "database" "auto") (database-dir root)
      (err/raise :engine/unsupported
                 (str "Unknown engine `" asked "`. Use memory, database or auto")
                 {:engine asked}))))

(defn- open-store
  "`{:store s}` over the database at `dir`, or `{:warning w}` when another process
   holds it: that session works in memory, without waiting."
  [root dir]
  (try
    {:store (graph-store/open-store {:dir dir :branch (branch root)})}
    (catch clojure.lang.ExceptionInfo e
      (if (= :database/locked (:type (ex-data e)))
        (let [w (str "working in memory: " (ex-message e))]
          (binding [*out* *err*] (println (str "kimun: " w)))
          {:warning w})
        (throw e)))))

(defn- asked-of-database
  "`(f store)` over the database the project at `cwd` already has, opened only to read:
   no database is made and nothing is published. Nil when the project has none yet, and
   when it cannot be read now (another process holds it, or it does not read back),
   which a notice saying `what` was not read tells."
  [cwd what f]
  (let [root (project-root cwd)
        config {:dir (database-dir root) :branch (branch root)}]
    (when (graph-store/stored? config)
      (try
        (let [store (graph-store/open-store config)]
          (try (f store)
               (finally (graph-store/release-store! store))))
        (catch Exception e
          (envelope/notice! (str what " was not read: " (ex-message e)))
          nil)))))

(defn statement-history
  "Since when the project at `cwd` says each proposition of `ids`, read from the
   database it already has (`kimun.graph-store.interface/statement-history`): `{id
   history}`. Nothing is written: no database is made and nothing is published, so the
   last publication is the last time a session kept in the database read the project.
   Nil when the project has no database yet, and when it cannot be read now (another
   process holds it, or it does not read back), which a notice says."
  [cwd ids]
  (asked-of-database cwd "since which publication each statement is said"
                     #(graph-store/statement-history % (set ids))))

(defn propositions-at
  "The propositions the project at `cwd` held at the publication `name` means, read from
   the database it already has (`kimun.graph-store.interface/propositions-at`):
   `{:publication p :propositions [..]}`, nil as `statement-history`."
  [cwd name]
  (asked-of-database cwd "what the project said at that publication"
                     #(graph-store/propositions-at % name)))

(defn statement-ids
  "The ids of the statements some publication of the project at `cwd` said that start
   with `prefix` (`kimun.graph-store.interface/ids-starting`), nil as `statement-history`."
  [cwd prefix]
  (asked-of-database cwd "which statements the publications said"
                     #(graph-store/ids-starting % prefix)))

(defn- open-stored-session!
  "Opens a session over the open store `store`, comparing the current
   git-blob watermark against the stored watermark to short-circuit on `:noop`,
   update only changed/deleted files on `:incremental-files`, or perform a full
   `:rebuild`. The three leave in `readers-cache` what the declared readers read; on
   `:noop` only their file patterns, as they were kept, so that no declaration is run."
  [root sources store opts session-box base-opts readers-cache]
    (try
      (let [;; taken before anything is read, so a file that changes meanwhile looks
            ;; changed to the next refresh! instead of already read
            sig (stat-sig-of root)
            all-files (repo-files root)
            old-wm (graph-store/latest-watermark store)
            ;; against the entries kept: a sync writes the one of a file it read as the
            ;; hash of its text, and git says the one of a committed file as its blob
            new-wm (watermark/compute host/host root sources all-files (:files old-wm))
            diff (watermark/diff old-wm new-wm)
            known (saved-problems root old-wm)
            ;; a database whose problems, or what its readings reached, are not known cannot
            ;; say them: read everything again
            mode (if (:reading-files known) (:mode diff) :rebuild)
            tol? (boolean (:tolerant? base-opts))
            hdb (when (not= :rebuild mode) (graph-store/latest-db store))]
        (cond
          (and (= :noop mode) hdb)
          (let [patterns (:reader-patterns known)
                ;; the readers themselves are got when a file changes (`apply-incremental-files!`)
                patterns (or patterns
                             (reader-patterns
                              (reading-assert-ops root sources [] tol?
                                                  (select-keys opts [:eval-cache :reading-mem-cache]))))
                _ (when readers-cache (reset! readers-cache {:patterns patterns}))
                s (session/open (assoc base-opts
                                       :store store
                                       :sources sources
                                       :hydrated-db hdb
                                       :skip-sync? true
                                       :state-extra (cond-> {:engine-mode :noop
                                                             :reading-rows (:reading known)
                                                             :reader-patterns patterns
                                                             :reading-files (:reading-files known)
                                                             :problems-file (problems-file-of root)
                                                             :stat-sig sig
                                                             ;; the one stored, which says the same files
                                                             :watermark old-wm}
                                                      (seq (:findings known))
                                                      (assoc :projection-report {:findings (:findings known)}))))]
            (reset! session-box s)
            {:root root
             :reading-errors []
             :declaration-errors (:declaration-errors (session/snapshot s))
             :session s})

          (and (= :incremental-files mode) hdb)
          (let [retract-set (into (:deleted-files diff) (:changed-files diff))
                changed-vec (vec (sort (:changed-files diff)))
                cache-opts (assoc (select-keys opts [:eval-cache :reading-mem-cache]) :no-disk-write? true)
                rdata (reading-assert-ops root sources [] tol? cache-opts)
                _ (remember-readers! readers-cache rdata)
                s (session/open (assoc base-opts
                                       :store store
                                       :sources sources
                                       :hydrated-db hdb
                                       :skip-sync? true
                                       :state-extra (cond-> {:engine-mode :incremental-files
                                                             :reading-rows (:reading known)
                                                             :reader-patterns (reader-patterns rdata)
                                                             :reading-files (:reading-files known)
                                                             :problems-file (problems-file-of root)
                                                             :stat-sig sig
                                                             :changed-files changed-vec
                                                             :deleted-files (vec (sort (:deleted-files diff)))
                                                             :watermark old-wm}
                                                      (seq (:findings known))
                                                      (assoc :projection-report {:findings (:findings known)}))))
                _ (reset! session-box s)
                ;; the same sync a live session does with the files that changed
                synced (apply-incremental-files!
                        root s retract-set changed-vec
                        {:sources sources
                         :readers-cache readers-cache
                         :tol? tol?
                         :cache-opts cache-opts
                         :activity-fn (fn [touched delta-db]
                                        (watermark/prov-activity host/host
                                                                 {:actor (or (:actor opts) "kimun")
                                                                  :retract-sources touched
                                                                  :asserted-ids (mapv :id (:propositions delta-db))
                                                                  :used-hashes (select-keys (:files new-wm) (vec touched))}))})]
            {:root root
             :reading-errors (:reading-errors synced)
             :declaration-errors (:declaration-errors (session/snapshot s))
             :session s})

          :else
          (reading-once
           (let [cache-opts (assoc (select-keys opts [:eval-cache :reading-mem-cache]) :no-disk-write? true)
                rdata (reading-assert-ops root sources all-files tol? cache-opts)
                _ (remember-readers! readers-cache rdata)
                s (session/open (assoc base-opts
                                       :store store
                                       :sources sources
                                       :post-source-ops (:ops rdata)
                                       :post-db-fn (projection-post-db-fn root sources cache-opts)
                                       :watermark #(watermark/as-read host/host new-wm @*read*)
                                       :state-extra {:engine-mode :rebuild
                                                     :reading-rows (vec (:reading-errors rdata))
                                                     :reader-patterns (reader-patterns rdata)
                                                     :reading-files (vec (:reading-files rdata))
                                                     :problems-file (problems-file-of root)
                                                     :stat-sig sig}))]
            (reset! session-box s)
            (save-problems! root s)
            {:root root
             :reading-errors (vec (or (:reading-errors rdata) []))
             :declaration-errors (:declaration-errors (session/snapshot s))
             :session s}))))
      (catch Throwable t
        ;; once a session has the store, closing it releases it
        (try (if-let [s @session-box]
               (session/close! s)
               (graph-store/release-store! store))
             (catch Throwable _ nil))
        (throw t))))

(defn open-project-session
  "Opens a live `kimun.session.session` loaded with `base-plugins`, all governed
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
         dir (database-choice root opts)
         allow-writes? (not (:read-only opts))
         tol? (boolean (or (:tolerant? opts) (:tolerant opts)))
         cache-opts (select-keys opts [:eval-cache :reading-mem-cache])
         post-db-fn (when-not (:no-reading opts)
                      (projection-post-db-fn root sources cache-opts))
         session-box (atom nil)
         readers-cache (or (:readers-cache-atom opts) (atom nil))
         synced-files (or (:synced-files-atom opts) (atom {}))
         full-reload! (fn []
                        (when-let [s @session-box]
                          (let [;; taken before they are read: a file edited meanwhile does not
                                ;; match what is on disk and stays pending
                                stats (into {} (map (fn [rel] [rel (file-stat-2 root rel)])) (project-files root))
                                srcs (project-sources root)]
                            (reset! synced-files {})
                            (reload-from-disk! root s srcs {:no-reading (:no-reading opts)
                                                            :tol? tol?
                                                            :cache-opts cache-opts
                                                            :readers-cache readers-cache})
                            ;; the include, the lock and what it mounts are not among them: a change
                            ;; there reopens
                            (swap! synced-files into stats))))
         sync-files! (fn [s changed deleted]
                       (let [stats (into {} (map (fn [p] [p (file-stat-2 root p)])) (concat changed deleted))]
                         (apply-incremental-files! root s (into (set deleted) changed) (vec changed)
                                                   {:readers-cache readers-cache
                                                    :tol? tol?
                                                    :cache-opts cache-opts})
                         (swap! synced-files into stats)))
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
                          ;; a path that is no longer a file was deleted: retracted, not read
                          (let [{present true absent false} (group-by #(.isFile (include/file-of root %)) paths)]
                            (sync-files! s present absent)
                            (db/summary (:db (session/snapshot s))))
                          (full-reload!)))))
         ;; compares the disk with the watermark the session keeps
         refresh-fn (fn []
                      (let [s @session-box
                            remembered (when (and s (not (:no-reading opts)))
                                         (session/remembered s))
                            kept (:watermark remembered)]
                        (if-not kept
                          (do (full-reload!)
                              {:changed [] :deleted [] :reloaded? true})
                          (let [;; stats first, walking the disk without git over the ignored
                                ;; set the last signature kept: the same signature means
                                ;; nothing the session may read changed
                                lock-files (locked-watch-files root)
                                sig (watermark/stat-signature root lock-files (:ignored (:stat-sig remembered)))]
                            (if (= sig (:stat-sig remembered))
                              {:changed [] :deleted []}
                              (let [differ (stat-differ (:stat-sig remembered) sig)]
                                (if (and (seq differ)
                                         (every? #(plain-edit? kept sig %) differ))
                                  ;; only ordinary files already in the mark changed their
                                  ;; stats: recompute just their entries (watermark/observe
                                  ;; inside the sync), without asking git; a new file does
                                  (let [;; another size is another content; with the same size the
                                        ;; content says whether the file was only touched
                                        size-of (fn [signature rel] (second (get-in signature [:stats rel])))
                                        same-size (sort (filter #(= (size-of (:stat-sig remembered) %) (size-of sig %)) differ))
                                        seen (when (seq same-size)
                                               (watermark/observe host/host root kept same-size []))
                                        touched (into #{} (filter #(= (get-in kept [:files %]) (get-in seen [:files %]))) same-size)
                                        changed (vec (sort (remove touched differ)))]
                                    (when (seq changed) (sync-files! s changed []))
                                    (session/remember! s {:stat-sig sig} (:last-sync (session/remembered s)))
                                    {:changed changed :deleted []})
                                  (let [;; something may read changed: ask git, and keep the
                                    ;; signature taken now — with the ignored set recomputed —
                                    ;; before reading, so a file that changes meanwhile looks
                                    ;; changed to the next refresh! instead of already read
                                    sig (watermark/stat-signature root lock-files (watermark/ignored-skip-set root))
                                    now (watermark/compute host/host root (project-sources root) (repo-files root) (:files kept))
                                    {:keys [changed-files deleted-files]}
                                    ;; over one declaration mark, so it names the files that differ and not all of them
                                    (watermark/diff (assoc kept :decl-fp (:decl-fp now)) now)
                                    changed (vec (sort changed-files))
                                    deleted (vec (sort deleted-files))
                                    reload? (or (not= (:decl-fp kept) (:decl-fp now))
                                                (some declaration-or-lock-path? (concat changed deleted)))]
                                (cond
                                  reload? (full-reload!)
                                  (or (seq changed) (seq deleted)) (sync-files! s changed deleted))
                                ;; also when git ignores what changed and the answer was
                                ;; no changes: the new signature is kept, so the next
                                ;; refresh! is fast again
                                (when-not reload?
                                  (session/remember! s {:stat-sig sig} (:last-sync (session/remembered s))))
                                (cond-> {:changed changed :deleted deleted}
                                  reload? (assoc :reloaded? true))))))))))
         extra-fns (when-let [sdk (:sdk opts)]
                     (sdk {:root root
                           :session-box session-box
                           :allow-writes? allow-writes?
                           :reload-fn reload-fn
                           :refresh-fn refresh-fn
                           :synced-files-atom synced-files
                           :cache-opts cache-opts}))
         base-opts {:host host/host
                    :eval-cache (:eval-cache opts)
                    :root (str root)
                    :base-plugins base-plugins
                    :extra-fns extra-fns
                    :allow-writes? allow-writes?
                    :tolerant? tol?}]
     (let [{:keys [store warning]} (when (and dir (not (:no-reading opts)))
                                     (open-store root dir))
           info
           (if store
             (open-stored-session! root sources store opts session-box base-opts readers-cache)
             (reading-once
              (let [;; taken before reading, so a file that arrives meanwhile looks changed to
                    ;; the next refresh! instead of already read
                    wm (when-not (:no-reading opts)
                         (watermark/compute host/host root sources (repo-files root)))
                    sig (when-not (:no-reading opts)
                          (stat-sig-of root))
                    reading-data (when-not (:no-reading opts)
                                   (reading-assert-ops root sources nil tol? cache-opts))
                    _ (when-not (:no-reading opts)
                        (remember-readers! readers-cache reading-data))
                    session (session/open (assoc base-opts
                                                 :sources sources
                                                 :post-source-ops (:ops reading-data)
                                                 :post-db-fn post-db-fn
                                                 :watermark (when wm #(watermark/as-read host/host wm @*read*))
                                                 :state-extra (when sig {:stat-sig sig})))]
                (reset! session-box session)
                (keep-reading-state! root session reading-data)
                {:root root
                 :reading-errors (vec (or (:reading-errors reading-data) []))
                 :declaration-errors (:declaration-errors (session/snapshot session))
                 :session session})))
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
        (some-> (problem-line (:session info)) envelope/notice!)
        (session/close! (:session info))))))

(def ^:dynamic *lender*
  "`(fn [root opts f])` of a process that keeps sessions open (the service), nil elsewhere:
   it runs `f` with the info of a session of `root` brought up to date with its files."
  nil)

(defn with-lender
  "Runs `(body)` with `lender` answering `with-read-session`."
  [lender body]
  (binding [*lender* lender]
    (body)))

(defn with-read-session
  "Runs `(f info)` over a read-only in-memory session of the project at `cwd`: the one the
   lender of this thread keeps, else one opened and closed here. `opts`: `:sdk`,
   `:tolerant?`, `:quiet?` (no warning of documents with problems). `f` must only read:
   the session may serve the next command."
  [cwd opts f]
  (let [quiet? (:quiet? opts)
        opts (-> opts (dissoc :quiet?) (assoc :memory true :read-only true))
        use! (fn [info]
               (try (f info)
                    (finally
                      (when-not quiet?
                        (some-> (problem-line (:session info)) envelope/notice!)))))]
    (if-let [lend *lender*]
      ;; no lender inside `f`: a second loan could reopen the session in use
      (lend (project-root cwd) opts (fn [info] (binding [*lender* nil] (use! info))))
      (let [info (open-project-session cwd opts)]
        (try (use! info)
             (finally (session/close! (:session info))))))))

(defn has-project-sources?
  "True when `root` has local `kimun/**/*.clj` files or `.clj` entries pinned via `kimun.lock.edn`."
  [root]
  (boolean (or (seq (project-files root))
               (seq (pkg-resolver/locked-clj-entries root)))))

(defn warnings
  "The warnings of the open session `info`, with what its store could not keep up
   to now."
  [{:keys [session] :as info}]
  (vec (distinct (concat (:warnings info)
                         (session/store-warnings session)
                         (some-> (problem-line session) vector)))))

(defn session-backend
  "`:database` or `:memory`: where the db of `session` is kept."
  [session]
  (session/backend-kind session))

(defn eval-ro
  "Evaluates `forms` in a read-only in-memory session of the project at `root`
   (`with-read-session`) and returns the vector of unwrapped `:value`s. `sdk` is the
   SDK of the session."
  [sdk root & forms]
  (with-read-session
   (str root)
   {:sdk sdk}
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
