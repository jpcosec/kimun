(ns kimun.workspace.core
  "The warm workspace of one project root: stat signatures of its files (Merkle
   trees over `[mtime len]`, so a change is seen without hashing contents), the
   declaration dependency graph, and the live sessions keyed by backend and flags,
   kept in sync with the files through `kimun.project-session.core/apply-incremental-files!`
   or a reload when declarations change. Its state is an atom made by `new-state`,
   whose shape only this component knows; the caller holds it and passes it in."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.canon :as canon]
            [kimun.kernel.interface.merkle :as merkle]
            [kimun.git.interface :as git]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.declaration.interface :as declare]
            [kimun.include.interface :as include]
            [kimun.pkg.interface.resolver :as pkg-resolver]
            [kimun.sparql.interface.sparql :as sparql]
            [kimun.session.interface.session :as session]
            [kimun.project-session.interface :as project-session])
  (:import [java.io File]))

(def ^:private ignored-dir-names
  "Directory names the stat walk never enters: git's own data and kimun's store. Which
   other files count is decided by the declarations (`file-scope`), not by a list."
  #{".git" ".kimun"})

(defn new-state
  "The state of the workspace of one root, to pass to the rest of this component: no
   sessions, no declaration graph, empty caches."
  []
  (atom {:eval-cache (atom {})
         :reading-mem-cache (atom {})
         :decl-graph nil
         :decl-graph-stats nil
         :declare-read-cache nil
         :sessions {}}))

(def ^:private ignore-file
  "The name of git's ignore files."
  include/ignore-file)

(defn- combined-regex
  "One `Pattern` matching any of `globs` (each compiled by `include/compile-glob`)."
  [globs]
  (re-pattern (str/join "|" (map #(str "(?:" (.pattern ^java.util.regex.Pattern (include/compile-glob %)) ")")
                                 globs))))

(defn file-scope
  "What the declarations of `sessions` (the live ones, by session key) read: the
   pattern of every reader (`:readers-cache`) and of every `{:files pattern}` target,
   and every anchored path, minus what git ignores under `root` (the readers'
   candidates are `git ls-files`, so they never see it) and cannot hold anything
   `kimun.include.edn` marks `:generated`. A superset: a file outside it is read by
   no declaration of no session, so its changes need no sync. Only the sessions on
   the declarations of `decl-stats` say it: another one is opened again, reading
   everything, when it is next asked. nil, everything counts, when that is not known:
   none of them reads (one opened with `:no-reading` says nothing of what readers
   would read), or one that does has not got its readers.

   `{:paths #{rel} :ignored #{rel} :by-ext {\".md\" true-or-Pattern} :any Pattern
   :decl-stats decl-stats}`, `:ignored` the ignored files and the closed directories
   (`include/unreadable-ignored`): when every glob ends in a literal extension, a file is
   matched only against the globs of its extension (`true` when one of them is
   `**/*.ext`, which needs no regex); `:any` is the single fallback pattern
   otherwise. Matching every walked file against all globs cost more than the walk
   itself (2026-12-10: 57 ms on 4 746 files). The ignore rules are part of
   `decl-stats`, so a change of them drops the scope."
  [root sessions decl-stats]
  (let [current (filter (fn [[_ e]] (= decl-stats (get-in e [:stat-sig :decl-stats]))) sessions)
        reading (for [[k e] current :when (not (:no-reading k))] e)]
    (when (and (seq reading)
               (every? #(some-> (:readers-cache %) deref) reading))
      (let [props (into [] (mapcat (fn [[_ e]] (:propositions (:db (session/snapshot (:session e)))))) current)
            pats (concat (for [e reading
                               :let [{:keys [patterns readers]} @(:readers-cache e)]
                               pattern (or patterns (keep :pattern readers))]
                           pattern)
                         (keep #(get-in % [:a :files]) props)
                         (keep #(get-in % [:b :files]) props))
            paths (into #{} (comp (mapcat (juxt #(get-in % [:a :anchor :path]) #(get-in % [:b :anchor :path])))
                                  (filter string?)
                                  (map include/normalize-path))
                        props)
            globs (sort (distinct (map #(str/replace (include/normalize-path %) #"^(\./)+" "")
                                       (filter string? pats))))
            ext-of (fn [g] (second (re-find #"(\.[^./*?\[\]{}]+)$" g)))
            by-ext (when (every? ext-of globs)
                     (into {} (map (fn [[ext gs]]
                                     [ext (if (some #(= % (str "**/*" ext)) gs) true (combined-regex gs))]))
                           (group-by ext-of globs)))]
        {:paths paths
         :ignored (or (include/unreadable-ignored (str root)) #{})
         :by-ext by-ext
         :any (when (and (nil? by-ext) (seq globs)) (combined-regex globs))
         :decl-stats decl-stats}))))

(defn- in-scope?
  "True when `rel` is in `scope` (`file-scope`), or there is no scope."
  [scope ^String rel]
  (or (nil? scope)
      (and (not (contains? (:ignored scope) rel))
           (or (contains? (:paths scope) rel)
               (if-let [by-ext (:by-ext scope)]
                 (let [m (some->> (str/last-index-of rel ".") (subs rel) (get by-ext))]
                   (or (true? m) (boolean (and m (re-matches m rel)))))
                 (boolean (some-> (:any scope) (re-matches rel))))))))

(defn- stat-of
  "`[mtime len ctime]` of `f`, read in one call; the ctime moves with a write that keeps
   the other two (`touch -r`, `cp -p`)."
  [^File f]
  (try (let [a (java.nio.file.Files/readAttributes (.toPath f) "unix:lastModifiedTime,size,ctime"
                                                   ^"[Ljava.nio.file.LinkOption;" (make-array java.nio.file.LinkOption 0))
             ms (fn [k] (.toMillis ^java.nio.file.attribute.FileTime (.get ^java.util.Map a k)))]
         [(ms "lastModifiedTime") (if (.canRead f) (.get ^java.util.Map a "size") -1) (ms "ctime")])
       ;; gone meanwhile, or a file system without these attributes
       (catch Exception _ [(.lastModified f) (.length f) 0])))

(def ^:private places-of-git
  "Per root, where its repository keeps ignore rules outside its tree: `{:exclude File :above
   [[rel File]]}`, the `info/exclude` file and the ignore files between the repository top and
   the root. Kept once found."
  (atom {}))

(defn- git-places
  "The entry of `places-of-git` for `root`, nil outside a git repository."
  [root]
  (or (get @places-of-git (str root))
      (let [start (.getCanonicalFile (File. (str root)))
            ups (take-while some? (iterate #(.getParentFile ^File %) start))]
        (when (some #(.exists (File. ^File % ".git")) ups)
          (let [{:keys [exit out]} (git/run root ["rev-parse" "--show-cdup" "--git-path" "info/exclude"])]
            (when (zero? exit)
              (let [[cdup exclude] (str/split-lines out)
                    n (count (re-seq #"[.][.]/" cdup))
                    places {:exclude (let [f (File. (str exclude))]
                                       (if (.isAbsolute f) f (File. start (str exclude))))
                            :above (vec (for [i (range 1 (inc n))]
                                          [(str (str/join (repeat i "../")) ignore-file)
                                           (File. ^File (nth ups i) ^String ignore-file)]))}]
                (swap! places-of-git assoc (str root) places)
                places)))))))

(def ^:private applying-rules
  "Per root, `[asked answer]` of the last `ignored-by-rule` over the folders of its ignore files."
  (atom {}))

(defn- ignore-rule-stats!
  "Records into transient `acc!` the stats of git's ignore rules, which say which files are seen:
   the ignore files `found` (relative paths) that git reads, the ones above `root` and
   `info/exclude`. git reads none under a folder a rule names or one that ignores itself whole:
   those are left out, so the answer is the same whether a walk entered such folders or not."
  [root found acc!]
  (let [dirs-of (fn [rel] (let [parts (pop (str/split rel #"/"))]
                            (map #(str/join "/" (take % parts)) (range 1 (inc (count parts))))))
        stats (into (sorted-map) (map (fn [rel] [rel (stat-of (File. (str root) (str rel)))])) found)
        dirs (vec (distinct (mapcat dirs-of (keys stats))))
        {:keys [exclude above]} (git-places root)
        above (vec (for [[rel ^File f] above :when (.isFile f)] [rel (stat-of f)]))
        exclude-stat (when (and exclude (.isFile ^File exclude)) (stat-of exclude))
        asked [dirs stats above exclude-stat]
        named (if (seq dirs)
                (let [[was answer] (get @applying-rules (str root))]
                  (if (= was asked)
                    answer
                    (let [answer (include/named-by-ignore-rule root dirs)]
                      (swap! applying-rules assoc (str root) [asked answer])
                      answer)))
                #{})
        whole (into #{} (filter #(include/self-closing-ignore-dir? (File. (str root) (str %)))) dirs)]
    (doseq [[rel st] stats
            :let [ds (dirs-of rel)]
            :when (not (or (some named ds) (some whole (butlast ds))))]
      (vswap! acc! assoc! rel st))
    (doseq [[rel st] above]
      (vswap! acc! assoc! rel st))
    (when exclude-stat
      (vswap! acc! assoc! ".git/info/exclude" exclude-stat))))

(defn- locked-decl-stats!
  "Records mtime/len stats for `kimun.include.edn` (it says which ignored declarations count),
   `kimun.lock.edn`, resolved locked `.clj` entries and git's ignore rules (`ignores`, the
   ignore files found under `root`) into transient `acc!`."
  [root ignores acc!]
  (ignore-rule-stats! root ignores acc!)
  (let [include-file (File. (str root) include/include-file)]
    (when (.isFile include-file)
      (vswap! acc! assoc! include/include-file (stat-of include-file))))
  (let [lock-file (File. (str root) "kimun.lock.edn")]
    (when (.isFile lock-file)
      (vswap! acc! assoc! "kimun.lock.edn" (stat-of lock-file))
      (doseq [{:keys [abs rel]} (pkg-resolver/locked-clj-entries root)
              :let [f (File. (str abs))]
              :when (.isFile f)]
        (vswap! acc! assoc! rel (stat-of f))))))

(defn- decl-dir-stats
  "Fast pure-Java stat walk of `kimun/**/*.clj` plus `kimun.lock.edn` locked
   entries and git's ignore rules for them under `root`, returning `{rel-path [mtime len ctime]}`."
  [root]
  (let [kimun-dir (File. (str root) "kimun")
        ignores (volatile! (if (.isFile (File. (str root) ^String ignore-file)) [ignore-file] []))
        acc (volatile! (transient {}))]
    (when (.isDirectory kimun-dir)
      (letfn [(walk-decl [^File dir ^String prefix]
                (when-let [children (.listFiles dir)]
                  (doseq [^File f children
                          :let [nm (.getName f)
                                rel (str prefix "/" nm)]]
                    (cond
                      (.isDirectory f) (walk-decl f rel)
                      (= nm ignore-file) (vswap! ignores conj rel)
                      (and (.isFile f) (str/ends-with? nm ".clj"))
                      (vswap! acc assoc! rel (stat-of f))))))]
        (walk-decl kimun-dir "kimun")))
    (locked-decl-stats! root @ignores acc)
    (persistent! @acc)))

(defn- file-stat
  "Returns `stat-of` relative path `rel` under `root`."
  [root rel]
  (stat-of (File. (str root) (str rel))))

(defn ensure-decl-graph!
  "Returns an up-to-date declaration dependency graph for `root` from
   `state-atom`, rebuilding or patching only when `kimun/**/*.clj` stats changed (always
   rebuilding when `kimun.include.edn` or `kimun.lock.edn` did)."
  [root state-atom]
  (let [cur-stats (decl-dir-stats root)
        {:keys [decl-graph decl-graph-stats eval-cache]} @state-atom]
    (if (and decl-graph (= cur-stats decl-graph-stats))
      decl-graph
      (let [changed-files (when decl-graph
                            (into []
                                  (for [[rel st] cur-stats
                                        :when (not= st (get decl-graph-stats rel))]
                                    rel)))
            deleted-files (when decl-graph
                            (into []
                                  (remove #(contains? cur-stats %))
                                  (keys decl-graph-stats)))
            g (if (and decl-graph (empty? deleted-files) (<= (count changed-files) 2)
                       (every? #(str/ends-with? % ".clj") changed-files))
                (try
                  (reduce (fn [g-acc rel]
                            (:graph (declare/validate-file-in-graph
                                     host/host g-acc rel (slurp (str (fs/path root rel)))
                                     {:eval-cache eval-cache})))
                          decl-graph
                          (include/visible-files root (sort changed-files)))
                  (catch Throwable _
                    (let [srcs (project-session/project-sources root)]
                      (declare/build-decl-graph host/host srcs {:eval-cache eval-cache}))))
                (let [srcs (project-session/project-sources root)]
                  (declare/build-decl-graph host/host srcs {:eval-cache eval-cache})))]
        (swap! state-atom assoc :decl-graph g :decl-graph-stats cur-stats)
        g))))

(defn- tree-over
  "The Merkle tree of `stats` (`{rel [mtime len ctime]}`). With `prev-stats` and
   `prev-tree` from the previous signature: the same tree when nothing changed, else
   one where every unchanged leaf keeps its hash and only changed leaves are
   digested (the result equals `merkle/build-tree` over `stats`)."
  [stats prev-stats prev-tree]
  (cond
    (and prev-tree (= stats prev-stats)) prev-tree
    prev-tree (let [old (:leaves prev-tree)]
                (merkle/build-tree host/host
                                   (persistent!
                                    (reduce-kv (fn [m k v]
                                                 (assoc! m k (if (= v (get prev-stats k))
                                                               (or (get old k) (canon/digest host/host v))
                                                               (canon/digest host/host v))))
                                               (transient {})
                                               stats))))
    :else (merkle/build-tree host/host stats)))

(defn stat-signature
  "Fast pure-Java filesystem stat walk under `root` returning
   `{:decl-stats {rel [mtime len ctime]} :file-stats {rel [mtime len ctime]} :decl-tree
   :file-tree}`, the trees Merkle over the stats. With the previous signature
   `prev`, unchanged trees and leaf hashes are reused: the walk is the cost, not
   hashing every file of the repo again (2026-12-09: 22 721 files took 2.5 s). With
   `scope` (`file-scope`), `:file-stats` holds only the files the declarations read."
  ([root] (stat-signature root nil))
  ([root prev] (stat-signature root prev nil))
  ([root prev scope]
   (let [root-file (File. (str root))
         decl-acc (volatile! (transient {}))
         file-acc (volatile! (transient {}))
         ignores (volatile! [])]
     (letfn [(walk-dir [^File dir ^String prefix]
               (when-let [children (.listFiles dir)]
                 (doseq [^File f children
                         :let [nm (.getName f)
                               rel (if (str/blank? prefix) nm (str prefix "/" nm))]]
                   (if (.isDirectory f)
                     (cond
                       (contains? ignored-dir-names nm) nil
                       ;; not entered, but its own ignore file may be why it stays closed
                       (contains? (:ignored scope) rel)
                       (when (.isFile (File. f ^String ignore-file))
                         (vswap! ignores conj (str rel "/" ignore-file)))
                       :else (walk-dir f rel))
                     (when (.isFile f)
                       (when (= nm ignore-file) (vswap! ignores conj rel))
                       (let [st (stat-of f)]
                         (cond
                           (and (str/starts-with? rel "kimun/") (str/ends-with? rel ".clj"))
                           (vswap! decl-acc assoc! rel st)

                           (in-scope? scope rel)
                           (vswap! file-acc assoc! rel st))))))))]
       (walk-dir root-file ""))
     ;; the declared read-only sources (`:sources` of kimun.include.edn) are watched under
     ;; their `@name/…` names, so a change there shows up like any project file's
     (doseq [[name entries] (include/source-tree root)
             :let [named (str "@" name "/")]
             {:keys [rel file]} entries
             :let [named-rel (str named rel)]
             :when (in-scope? scope named-rel)]
       (vswap! file-acc assoc! named-rel (stat-of file)))
     (locked-decl-stats! root @ignores decl-acc)
     (let [decl-stats (persistent! @decl-acc)
           file-stats (persistent! @file-acc)]
       {:decl-stats decl-stats
        :file-stats file-stats
        :decl-tree (tree-over decl-stats (:decl-stats prev) (:decl-tree prev))
        :file-tree (tree-over file-stats (:file-stats prev) (:file-tree prev))}))))

(defn current-signature!
  "`stat-signature` of `root` built over the last one kept in `state-atom`
   (`:last-stat-sig`), which it replaces, over the files of `:file-scope` (set from
   the declarations each time a session opens or syncs): what the resident computes
   before and after every request. When the declarations are no longer the ones that
   scope was taken from, it is dropped and everything counts."
  [root state-atom]
  (let [{:keys [last-stat-sig file-scope]} @state-atom
        scoped (stat-signature root last-stat-sig file-scope)
        sig (if (and file-scope (not= (:decl-stats file-scope) (:decl-stats scoped)))
              (do (swap! state-atom dissoc :file-scope)
                  (stat-signature root scoped nil))
              scoped)]
    (swap! state-atom assoc :last-stat-sig sig)
    sig))

(defn session-key
  "Resolves cache key for a session's backend and read-only/tolerant flags."
  [root opts]
  (let [kind (cond
               (:memory opts) :memory
               (:engine opts) (name (:engine opts))
               :else :auto)]
    {:kind kind
     :read-only (boolean (:read-only opts))
     :no-reading (boolean (:no-reading opts))
     :tolerant (boolean (or (:tolerant opts) (:tolerant? opts)))}))

(defn- rescope-signature
  "`sig` with `:file-stats` (and its tree) limited to `scope`, reusing leaf hashes."
  [sig scope]
  (let [stats (into {} (filter #(in-scope? scope (key %))) (:file-stats sig))]
    (assoc sig :file-stats stats :file-tree (tree-over stats (:file-stats sig) (:file-tree sig)))))

(defn- update-session-for-files!
  "Incrementally updates `session` when only non-declaration files changed, or
   reopens when declarations changed; projections are refreshed by
   `apply-incremental-files!`. Returns updated entry."
  [root state-atom sess-key entry stat-sig opts]
  (let [{:keys [eval-cache reading-mem-cache file-scope]} @state-atom
        ;; Both signatures over the scope in force: one taken before the scope was known
        ;; (the first request) would otherwise show every file outside it as deleted.
        differ? (not= (get-in entry [:stat-sig :file-tree :root]) (get-in stat-sig [:file-tree :root]))
        scoped (fn [sig] (if (and sig file-scope differ?) (rescope-signature sig file-scope) sig))
        old-sig (scoped (:stat-sig entry))
        stat-sig (scoped stat-sig)
        session (:session entry)
        tol? (:tolerant sess-key)
        no-read? (:no-reading sess-key)
        same-files? (= (get-in old-sig [:file-tree :root]) (get-in stat-sig [:file-tree :root]))
        same-decls? (= (get-in old-sig [:decl-tree :root]) (get-in stat-sig [:decl-tree :root]))]
    (cond
      (and same-files? same-decls?)
      entry

      same-decls?
      (if no-read?
        (let [updated (assoc entry :stat-sig stat-sig)]
          (swap! state-atom assoc-in [:sessions sess-key] updated)
          updated)
        (let [{:keys [changed-leaves deleted-leaves]}
              (if (and (:file-tree old-sig) (:file-tree stat-sig))
                (merkle/diff-trees (:file-tree old-sig) (:file-tree stat-sig))
                (let [old-files (:file-stats old-sig)
                      new-files (:file-stats stat-sig)]
                  {:deleted-leaves (into #{} (remove #(contains? new-files %)) (keys old-files))
                   :changed-leaves (into #{} (filter #(not= (get old-files %) (get new-files %))) (keys new-files))}))
              retract-set (into deleted-leaves changed-leaves)
              changed-vec (vec (sort changed-leaves))
              {:keys [work]} (project-session/apply-incremental-files!
                              root session retract-set changed-vec
                              {:readers-cache (:readers-cache entry)
                               :tol? tol?
                               :cache-opts {:eval-cache eval-cache :reading-mem-cache reading-mem-cache}})
              updated (assoc entry :stat-sig stat-sig :last-sync (assoc work :path :incremental))]
          (swap! state-atom assoc-in [:sessions sess-key] updated)
          updated))

      :else
      ;; opened before the old one closes, so both share the database and closing
      ;; does not wait for what is left to write
      (let [info (project-session/open-project-session root (assoc opts
                                                                  :eval-cache eval-cache
                                                                  :reading-mem-cache reading-mem-cache))
              fresh {:session (:session info)
                     :declaration-errors (:declaration-errors info)
                     :warnings (:warnings info)
                     :readers-cache (:readers-cache info)
                     :synced-files (:synced-files info)
                     :stat-sig stat-sig
                     :last-sync {:path :reopen :reason :declarations-changed}}]
        (session/close! session)
        (swap! state-atom assoc-in [:sessions sess-key] fresh)
        fresh))))

(defn sessions-status
  "One row per live session of `state-atom`: its key and how it was last brought up to
   date (`:last-sync`: `:path` `:incremental` with the work counts of
   `kimun.project-session.core/apply-incremental-files!`, `:already-applied` when the
   declarations that changed were already in the session, or `:reopen` with its `:reason`)."
  [state-atom]
  (vec (for [[k e] (:sessions @state-atom)]
         {:session k :last-sync (:last-sync e)})))

(defn- rescope!
  "After sessions opened, synced or reloaded: sets `:file-scope` from all of them and,
   when it changed, limits the signatures kept (every session's, `:last-stat-sig` and
   the `declare read` cache's) to it, so the next request compares like with like
   instead of seeing every file that left the scope as deleted."
  [root state-atom]
  (let [{:keys [sessions last-stat-sig] old :file-scope} @state-atom
        scope (file-scope root sessions (:decl-stats last-stat-sig))
        rescope (fn [sig] (when sig (rescope-signature sig scope)))
        scope-key (fn [s] (when s [(update-vals (or (:by-ext s) {}) str) (str (:any s)) (:paths s) (:ignored s)]))
        changed? (not= (scope-key scope) (scope-key old))]
    (swap! state-atom
           (fn [st]
             (cond-> (assoc st :file-scope scope)
               changed? (-> (update :last-stat-sig rescope)
                            (update :sessions #(into {} (map (fn [[k e]] [k (update e :stat-sig rescope)])) %)))
               (and changed? (:declare-read-cache st)) (update-in [:declare-read-cache :stat-sig] rescope))))
    nil))

(defn ensure-session!
  "Returns cached `{:session :declaration-errors :warnings :readers-cache :synced-files :stat-sig}`
   entry for `sess-key`, updating incrementally when files changed or opening one via
   `eval-cache` and `reading-mem-cache`."
  [root state-atom sess-key stat-sig opts]
  (let [{:keys [eval-cache reading-mem-cache sessions file-scope]} @state-atom
        existing (get sessions sess-key)
        entry (if existing
                (update-session-for-files! root state-atom sess-key existing stat-sig opts)
                ;; what a session not yet open reads is unknown: its signature holds everything
                (let [stat-sig (if file-scope
                                 (do (swap! state-atom dissoc :file-scope)
                                     (current-signature! root state-atom))
                                 stat-sig)
                      info (project-session/open-project-session root (assoc opts
                                                                             :eval-cache eval-cache
                                                                             :reading-mem-cache reading-mem-cache))
                      fresh {:session (:session info)
                             :declaration-errors (:declaration-errors info)
                             :warnings (:warnings info)
                             :readers-cache (:readers-cache info)
                             :synced-files (:synced-files info)
                             :stat-sig stat-sig}]
                  (swap! state-atom assoc-in [:sessions sess-key] fresh)
                  fresh))]
    (if (identical? entry existing)
      entry
      (do (rescope! root state-atom)
          (get-in @state-atom [:sessions sess-key])))))

(defn- drop-session!
  "Forgets and closes the session of `sess-key`, if there is one."
  [state-atom sess-key]
  (when-let [{:keys [session]} (get-in @state-atom [:sessions sess-key])]
    (swap! state-atom update :sessions dissoc sess-key)
    (try (session/close! session) (catch Throwable _ nil))))

(defn lend-session!
  "The lender of the sessions of `root` (`kimun.project-session.interface/with-lender`): runs
   `(f info)` over the session kept for `opts`, brought up to date as `ensure-session!` does,
   and answers what it answers. Its key is its own, so what a user evaluates never reaches
   it. A session that failed to sync, or whose db `f` changed, is dropped: the next loan
   opens it again. A project other than `root` gets a session of its own, closed here."
  [root state-atom asked-root opts f]
  (if-not (= root (str (fs/real-path asked-root)))
    (project-session/with-project-session (str asked-root) opts f)
    (let [sess-key (assoc (session-key root opts) :lent true)
          {:keys [session] :as entry}
          (try (ensure-session! root state-atom sess-key (current-signature! root state-atom) opts)
               (catch Throwable t
                 (drop-session! state-atom sess-key)
                 (throw t)))
          before (:db (session/snapshot session))]
      (try
        (f (assoc entry
                  :root (fs/path root)
                  :reading-errors (vec (:reading-rows (session/remembered session)))))
        (finally
          (when-not (identical? before (:db (session/snapshot session)))
            (drop-session! state-atom sess-key)))))))

(defn sync-after-command!
  "Reconciles `state-atom` and `entry` after an `eval` or plugin command runs,
   skipping redundant re-reading for files already incrementally synced into
   `(:session entry)` by `reload-fn` during execution. `:synced-files` of the entry
   is a map `{rel stat-or-:deleted}` of every file the session applied while the
   command ran, declaration files included: a declaration change whose files are
   all applied with the content they have now does not reopen the project (the same
   `sync-sessions-after-add!` does for `declare add`), it only moves `:stat-sig`."
  [root state-atom sess-key entry stat-sig after-sig opts]
  ;; what the session has seen: a session just opened saw more than the request did
  (let [stat-sig (or (:stat-sig entry) stat-sig)]
    (when (or (not= (get-in stat-sig [:file-tree :root]) (get-in after-sig [:file-tree :root]))
              (not= (get-in stat-sig [:decl-tree :root]) (get-in after-sig [:decl-tree :root])))
      (let [decl-changed? (not= (get-in stat-sig [:decl-tree :root]) (get-in after-sig [:decl-tree :root]))
            already-synced (or (some-> (:synced-files entry) deref) {})
            old-files (:file-stats stat-sig)
            new-files (:file-stats after-sig)
            {:keys [changed-leaves deleted-leaves]} (merkle/diff-trees (:file-tree stat-sig) (:file-tree after-sig))
            deleted deleted-leaves
            remaining-changed (into #{} (remove already-synced) changed-leaves)
            ;; a declaration file the session already applied counts as applied only
            ;; while the content it applied is the one on disk now (mtime+len): an edit
            ;; made by hand during the command stays pending and reopens
            decl-applied? (fn [rel]
                            (and (contains? already-synced rel)
                                 (= (take 2 (get already-synced rel))
                                    (take 2 (get (:decl-stats after-sig) rel)))))
            decl-pending? (if decl-changed?
                             (let [{:keys [changed-leaves deleted-leaves]}
                                   (merkle/diff-trees (:decl-tree stat-sig) (:decl-tree after-sig))]
                               (or (some (complement decl-applied?) changed-leaves)
                                   (some #(not= :deleted (get already-synced %)) deleted-leaves)))
                             false)]
        (swap! state-atom
               (fn [s]
                 (cond-> (assoc s :declare-read-cache nil)
                   decl-changed? (assoc :decl-graph nil :decl-graph-stats nil))))
        (if (and (or (not decl-changed?) (not decl-pending?))
                 (empty? deleted)
                 (empty? remaining-changed))
          (swap! state-atom
                 (fn [s]
                   (cond-> (assoc-in s [:sessions sess-key :stat-sig] after-sig)
                     decl-changed? (assoc-in [:sessions sess-key :last-sync] {:path :already-applied}))))
          (let [base-file-stats (merge old-files (select-keys new-files already-synced))
                effective-old (cond-> (assoc stat-sig
                                            :file-stats base-file-stats
                                            :file-tree (merkle/build-tree host/host base-file-stats))
                                ;; the session already has these declarations: they are not a change
                                (and decl-changed? (not decl-pending?))
                                (assoc :decl-stats (:decl-stats after-sig)
                                       :decl-tree (:decl-tree after-sig)))]
            (update-session-for-files! root state-atom sess-key (assoc entry :stat-sig effective-old) after-sig opts)))))))

(defn- patch-declare-read-cache!
  "Updates `:declare-read-cache` in place for `rel` when `after-res` added only
   relations/propositions with no warnings and affected only `rel`; otherwise clears it."
  [state-atom rel new-st add-data after-res affected-files]
  (if-let [cached (:declare-read-cache @state-atom)]
    (let [old-env (:envelope cached)
          new-decls (:declarations add-data)
          can-patch? (and after-res
                          (empty? new-decls)
                          (= #{rel} affected-files)
                          (empty? (:warnings after-res))
                          (empty? (:warnings old-env)))]
      (if-not can-patch?
        (swap! state-atom assoc :declare-read-cache nil)
        (let [old-files (get-in old-env [:data :files])
              replaced? (atom false)
              files1 (mapv (fn [entry]
                             (if (= rel (:file entry))
                               (do (reset! replaced? true) after-res)
                               entry))
                           old-files)
              files2 (if @replaced?
                       files1
                       (vec (sort-by :file (conj files1 after-res))))
              new-summary (merge (get-in old-env [:data :summary])
                                 {:files (count files2)
                                  :relations (transduce (map (comp count :relations)) + files2)
                                  :propositions (transduce (map (comp count :propositions)) + files2)})
              new-env (-> old-env
                          (assoc-in [:data :files] files2)
                          (assoc-in [:data :summary] new-summary))
              new-stat-sig (assoc-in (:stat-sig cached) [:decl-stats rel] new-st)]
          (swap! state-atom assoc :declare-read-cache {:stat-sig new-stat-sig :envelope new-env}))))
    nil))

(defn- reload-session!
  "Reloads open resident `session` from current disk `root` sources and syncs its `:stat-sig`."
  [root state-atom sess-key {:keys [session readers-cache]} eval-cache reading-mem-cache]
  (project-session/reload-from-disk! root session (project-session/project-sources root)
                                     {:no-reading (:no-reading sess-key)
                                      :tol? (:tolerant sess-key)
                                      :cache-opts {:eval-cache eval-cache :reading-mem-cache reading-mem-cache}
                                      :readers-cache readers-cache})
  (swap! state-atom assoc-in [:sessions sess-key :stat-sig] (current-signature! root state-atom)))

(defn- sync-sessions-after-add!
  "Updates open resident sessions after `declare add` succeeded on `rel-file`,
   using `after-res` and `new-st` directly without scanning or reading other `.clj` files."
  [root state-atom add-data after-res new-st affected-files]
  (let [rel (:file add-data)
        new-props (:propositions add-data)
        new-rels (:relations add-data)
        new-decls (:declarations add-data)
        {:keys [eval-cache reading-mem-cache sessions]} @state-atom
        prop-ops (mapv (fn [p]
                         (cond-> {:op :assert
                                  :r (:r p)
                                  :a (:a p)
                                  :b (:b p)
                                  :context (:context p)
                                  :at (:at p)
                                  :how (:how p)
                                  :by (:by p)}
                           (:reason p) (assoc :reason (:reason p))
                           (:replaces p) (assoc :replaces (:replaces p))
                           (some? (:probability p)) (assoc :probability (:probability p))))
                       new-props)
        rel-ops (when (and (seq sessions) (empty? new-decls) (seq new-rels))
                  (let [after (or after-res
                                  (let [srcs (project-session/project-sources root)]
                                    (first (:results (declare/read-project-affected host/host srcs [rel] {:eval-cache eval-cache})))))
                        ctx-str (:context after)]
                    (mapv (fn [r-name]
                            (let [spec (get-in after [:relations r-name])]
                              {:op :def-relation
                               :relation r-name
                               :doc (:doc spec)
                               :kind (or (:kind spec) :property)
                               :context ctx-str
                               :at {:file rel :line 1}
                               :how (:how spec)
                               :by (:by spec)}))
                          new-rels)))
        inc-ops (into (vec rel-ops) prop-ops)
        can-inc? (and (empty? new-decls)
                      (or (nil? affected-files) (= #{rel} affected-files))
                      (seq inc-ops))]
    (doseq [[sess-key {:keys [session] :as entry}] (remove (comp :lent key) sessions)]
      (if (and can-inc?
               (not (:read-only sess-key))
               (let [db (:db (session/snapshot session))]
                 (not-any? #(= :calculated (:how %)) (:propositions db))))
        (do
          (session/transact! session inc-ops)
          (swap! state-atom assoc-in [:sessions sess-key :stat-sig :decl-stats rel] new-st))
        (reload-session! root state-atom sess-key entry eval-cache reading-mem-cache)))))

(defn cached-declare-read!
  "The `declare read` envelope of the whole project: the one kept for the current stat
   signature, else what `(read warm)` answers, which is kept. `warm` is `{:eval-cache
   :reading-mem-cache :projection-problems}`, to merge into the context of the command:
   the last one answers from the session of `opts`, which it opens or brings up to date
   and keeps."
  [root state-atom opts read]
  (let [stat-sig (current-signature! root state-atom)
        cached (:declare-read-cache @state-atom)
        problems (fn []
                   (project-session/projection-problems
                    (:session (ensure-session! root state-atom (session-key root opts) stat-sig opts))))]
    (if (and cached (= stat-sig (:stat-sig cached)))
      (:envelope cached)
      (let [env (read (assoc (select-keys @state-atom [:eval-cache :reading-mem-cache])
                             :projection-problems problems))
            ;; opening that session may have narrowed what counts
            scope (:file-scope @state-atom)]
        (swap! state-atom assoc :declare-read-cache
               {:stat-sig (cond-> stat-sig scope (rescope-signature scope)) :envelope env})
        env))))

(defn- record-change!
  "Takes what a declaration change left in `env` (the file in its `:data`, the new
   declaration graph and the re-read file in its metadata) into the graph and the
   `declare read` cache of `state-atom`. Returns `{:data :after :stat :affected}`, what
   the open sessions are brought up to date with."
  [root state-atom env]
  (let [{:kimun.declare/keys [after graph affected-files]} (meta env)
        data (:data env)
        rel (:file data)
        new-st (file-stat root rel)]
    (when graph
      (swap! state-atom (fn [s]
                          (-> s
                              (assoc :decl-graph graph)
                              (assoc-in [:decl-graph-stats rel] new-st)))))
    (patch-declare-read-cache! state-atom rel new-st data after affected-files)
    {:data data :after after :stat new-st :affected affected-files}))

(defn- drop-lent-sessions!
  "Drops the lent sessions: after a change of declarations the next loan opens them again,
   which costs the command that needs one and not the write."
  [state-atom]
  (run! #(drop-session! state-atom %) (filter :lent (keys (:sessions @state-atom)))))

(defn add-declaration!
  "Runs `(add warm)`, the command that adds a declaration, and when it added one brings
   the graph, the `declare read` cache and the open sessions up to date. `warm` is
   `{:eval-cache :decl-graph}`, to merge into the context of the command. Returns its
   envelope."
  [root state-atom add]
  (let [graph (ensure-decl-graph! root state-atom)
        env (add {:eval-cache (:eval-cache @state-atom) :decl-graph graph})]
    (when (true? (get-in env [:data :added]))
      (let [{:keys [data after stat affected]} (record-change! root state-atom env)]
        (drop-lent-sessions! state-atom)
        ;; a repetition that changes what stands is only said right by reading the file again
        (sync-sessions-after-add! root state-atom data after stat
                                  (if (:kimun.declare/restated (meta env)) #{} affected))
        (current-signature! root state-atom)
        (rescope! root state-atom)))
    env))

(defn remove-declaration!
  "As `add-declaration!`, for the command that removes a declaration: every open session
   is reloaded."
  [root state-atom remove-command]
  (let [graph (ensure-decl-graph! root state-atom)
        {:keys [eval-cache reading-mem-cache sessions]} @state-atom
        env (remove-command {:eval-cache eval-cache :decl-graph graph})]
    (when (true? (get-in env [:data :removed]))
      (record-change! root state-atom env)
      (drop-lent-sessions! state-atom)
      (doseq [[sess-key entry] (remove (comp :lent key) sessions)]
        (reload-session! root state-atom sess-key entry eval-cache reading-mem-cache))
      (current-signature! root state-atom)
      (rescope! root state-atom))
    env))

(defn close-sessions!
  "Closes every open session held in `state-atom` (databases included)."
  [state-atom]
  (let [sessions (:sessions @state-atom)]
    (swap! state-atom assoc :sessions {})
    (doseq [[_ {:keys [session]}] sessions]
      (try (session/close! session) (catch Throwable _ nil)))))

(defn eval-in-session
  "Evaluates `code` against the workspace `session`: `{:value :db :mutated?
   :backend :summary}` (the caller decides what a mutation means)."
  [session code]
  (let [before (:db (session/snapshot session))
        {:keys [value db]} (session/eval! session code)]
    {:value value
     :db db
     :mutated? (not= before db)
     :backend (project-session/session-backend session)
     :summary (db/summary db)}))

(defn summary
  "Counts of the live db of `session` (`kimun.graph.interface.db/summary`)."
  [session]
  (db/summary (:db (session/snapshot session))))

(defn sparql
  "Read-only SPARQL `query` over the live db of `session`
   (`kimun.sparql.interface.sparql/query`; `opts` `:contexts`, `:limit`)."
  [session query opts]
  (sparql/query (:db (session/snapshot session)) query opts))
