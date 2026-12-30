(ns kimun.include.core
  "What a repo versions in git, from `kimun.include.edn` (docs/v2/13): the config, the plan of declared files, git's tracked and staged lists, the drift between them and the managed `.gitignore` block. Read-only except where the caller writes."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.git.interface :as git]
            [kimun.include.config :as inc])
  (:import [java.io File]))

(def ignore-file
  "The name of git's ignore files."
  ".gitignore")

(def ^:private managed-start "# >>> kimun include (managed) >>>")
(def ^:private managed-end "# <<< kimun include <<<")
(def include-file
  "Name of the include declaration at the root of a repo."
  "kimun.include.edn")

(defn- git-out
  "The stdout of `git ARGS...` in `root`; raises `:include/invalid` when git fails."
  [root args]
  (let [r (git/run root args)]
    (when-not (zero? (:exit r))
      (err/raise :include/invalid
                 (str "git " (str/join " " args) " failed in " root ": " (str/trim (str (:err r))))
                 {}))
    (:out r)))

(defn repo-root
  "The git top level for `ctx`; raises `:include/invalid` when outside a repo."
  [{:keys [cwd]}]
  (or (git/repo-root cwd)
      (err/raise :include/invalid (str "not inside a git repository: " cwd) {:cwd (str cwd)})))

(defn- load-config
  "Parses `kimun.include.edn` at `root`; raises `:include/missing` when absent."
  [root]
  (let [f (fs/path root include-file)]
    (when-not (fs/regular-file? f)
      (err/raise :include/missing
                 (str "no " include-file " at " root "; a repo declares what it versions with one")
                 {:path (str f)}))
    (inc/parse (slurp (str f)))))

(defn- split-z
  "Splits NUL-separated string into non-empty path vector."
  [s]
  (if (str/blank? (str s)) [] (vec (remove str/blank? (str/split (str s) #"\u0000")))))

(defn git-tracked
  "Paths git tracks relative to `root`."
  [root]
  (split-z (git-out root ["ls-files" "-z"])))

(defn git-staged
  "Staged added/copied/modified/renamed paths relative to `root`."
  [root]
  (split-z (git-out root ["diff" "--cached" "--name-only" "--diff-filter=ACMR" "-z"])))

(defn- glob-dir
  "Directory prefix of `glob` before its first wildcard."
  [glob]
  (let [idxs (keep (fn [c] (str/index-of glob c)) ["*" "?" "[" "{"])
        idx (when (seq idxs) (apply min idxs))
        cut (if (number? idx) (subs glob 0 idx) glob)
        slash (str/last-index-of cut "/")]
    (if slash (subs cut 0 slash) "")))

(defn generated-globs
  "The `:generated` globs of `<root>/kimun.include.edn`: what kimun reads although git
   ignores it. [] without that file."
  [root]
  (if (fs/regular-file? (fs/path root include-file)) (:generated (load-config root)) []))

(defn exclude-globs
  "The `:exclude` globs of `<root>/kimun.include.edn`: the paths the project declares as
   not its documents (e.g. a wiki's copies of external sources). [] without that file
   or the key."
  [root]
  (if (fs/regular-file? (fs/path root include-file))
    (vec (:exclude (load-config root)))
    []))

(defn may-hold-generated?
  "True when the path `rel` (a file or a directory) can be, hold or lie under something one
   of `globs` matches, by the literal directory each glob starts with."
  [globs rel]
  (boolean (some (fn [g]
                   (let [d (glob-dir g)]
                     (or (= "" d) (= d rel) (str/starts-with? d (str rel "/")) (str/starts-with? rel (str d "/")))))
                 globs)))

(defn self-closing-ignore-dir?
  "True when the ignore file of directory `dir` ignores everything in it and brings nothing
   back (a bare `*` and no `!` line), as the virtualenvs and tool caches write theirs."
  [^File dir]
  (let [f (File. dir ^String ignore-file)]
    (and (.isFile f)
         (let [lines (try (map str/trim (str/split-lines (slurp f))) (catch Exception _ nil))]
           (boolean (and (some #{"*"} lines) (not-any? #(str/starts-with? % "!") lines)))))))

(defn named-by-ignore-rule
  "Which of the directories `dirs` (relative to `root`) a git ignore rule names, whatever they
   hold now (`check-ignore --no-index`). Empty outside a git work tree."
  [root dirs]
  (if (seq dirs)
    (let [nul (str (char 0))
          {:keys [exit out]} (git/run root ["check-ignore" "--no-index" "-z" "--stdin"]
                                      :in (str (str/join nul dirs) nul))]
      (if (zero? exit)
        (into #{} (remove str/blank?) (str/split out (re-pattern nul)))
        #{}))
    #{}))

(defn- closed-dirs
  "The directories of `ignored` (`git/ignored-paths`) under which nothing can show up without a
   change of the ignore rules that are read: named by one (`named-by-ignore-rule`), or ignoring
   themselves whole (`self-closing-ignore-dir?`). A directory git lists only because all it
   holds now is ignored is not closed."
  [root ignored]
  (let [dirs (filterv #(.isDirectory (File. (str root) (str %))) ignored)
        named (named-by-ignore-rule root dirs)]
    (into #{} (filter #(or (named %) (self-closing-ignore-dir? (File. (str root) (str %))))) dirs)))

(defn unreadable-ignored
  "What git ignores under `root` (relative paths, whole ignored directories collapsed, as
   `git/ignored-paths` says) that no `:generated` glob of `<root>/kimun.include.edn` marks and
   that can hold nothing readable: the ignored files, and of the ignored directories only the
   closed ones — in a directory ignored just because of what it holds now, a new file may be
   readable, so it stays watched. The paths a stat walk of `root` must not enter (the ignore
   rules themselves stay watched). Nil outside a git work tree."
  [root]
  (when-let [ignored (git/ignored-paths (str root))]
    (let [marked (generated-globs root)
          closed (closed-dirs root ignored)]
      (into #{}
            (remove (fn [rel]
                      (or (may-hold-generated? marked rel)
                          (and (not (contains? closed rel))
                               (.isDirectory (File. (str root) (str rel)))))))
            ignored))))

(defn- matches-any? [globs]
  (let [rxs (mapv inc/compile-glob globs)]
    (fn [p] (boolean (some #(re-matches % p) rxs)))))

(defn- ignored-files
  "The untracked files git ignores under `dirs` (relative to `root`); nil outside git."
  [root dirs]
  (let [r (git/run root (into ["ls-files" "-z" "--others" "--ignored" "--exclude-standard" "--"] (distinct dirs)))]
    (when (zero? (:exit r)) (split-z (:out r)))))

(defn visible-files
  "`rels` (paths relative to `root`) without those git ignores, unless a `:generated` glob
   marks them. A versioned file is never ignored; outside git nothing is, nor is a path
   outside `root`."
  [root rels]
  (let [inside (remove #(or (str/starts-with? % "../") (fs/absolute? %)) rels)
        ignored (when (seq inside)
                  (set (ignored-files root (map #(first (str/split % #"/")) inside))))]
    (if (some #(contains? ignored %) rels)
      (let [marked? (matches-any? (generated-globs root))]
        (vec (remove #(and (contains? ignored %) (not (marked? %))) rels)))
      (vec rels))))

(defn generated-files
  "The files git ignores under `root` that a `:generated` glob marks, sorted: what the readers
   see besides git's own list. [] outside git; git is not asked when nothing is marked."
  [root]
  (let [globs (generated-globs root)]
    (if (empty? globs)
      []
      (->> (ignored-files root (map #(let [d (glob-dir %)] (if (= "" d) "." d)) globs))
           (filter (matches-any? globs)) distinct sort vec))))

(defn- parse-source-name
  "The `{:name :rest}` of a source-named path `@name/rest…`, or nil when it has not that
   shape. Syntactic only: whether `name` is a declared source is `source-named?`."
  [named-path]
  (when (string? named-path)
    (when-let [[_ name rest] (re-matches #"@([^/@]+)/(.+)" (str named-path))]
      {:name name :rest rest})))

(defn source-prefixed?
  "True when `named-path` has the shape `@name/rest…`. The name is a source only when
   declared (`:sources` of `kimun.include.edn`); otherwise it is an ordinary project path."
  [named-path]
  (boolean (parse-source-name named-path)))

(def ^:private protected-source-dirs
  "Directory names never read inside a declared source."
  #{".git" ".kimun"})

(def ^:private ctx-cache
  "Per project root, `{:stat [mtime len] :ctx …}`: the resolved `:sources`, reused until
   `kimun.include.edn` changes on disk, so a file read does not re-parse the declaration."
  (atom {}))

(defn- check-collisions!
  "Raises `:include/invalid` when a declared source `name` collides with a real `@name`
   file or directory of the project: a declared name must not shadow project paths."
  [root sources]
  (doseq [name (keys sources)]
    (when (fs/exists? (fs/path root (str "@" name)))
      (err/raise :include/invalid
                 (str "the declared source @" name " collides with the project path @" name
                      "/…: rename one of them")
                 {:source name :project-path (str "@" name)}))))

(defn source-ctx
  "The declared sources of the project at `root` as `{name {:declared p :abs a}}`
   (`a` the declared path made absolute; whether it is there is asked each time, since the
   folder may appear, go or move without the declaration changing), read once per change of `kimun.include.edn` (cached by its stat). Raises
   `:include/invalid` on a name collision with a real `@name` project path."
  [root]
  (let [jf (fs/file (fs/path root include-file))
        stat (when (.isFile ^java.io.File jf)
               [(.lastModified ^java.io.File jf) (.length ^java.io.File jf)])
        cached (get @ctx-cache (str root))]
    (if (and cached (= stat (:stat cached)))
      (:ctx cached)
      (let [cfg (if (.isFile ^java.io.File jf) (load-config root) {})
            sources (or (:sources cfg) {})
            _ (check-collisions! root sources)
            ctx (into {}
                      (map (fn [[name p]]
                             (let [fp (fs/path p)
                                   abs (str (if (fs/absolute? fp) fp (fs/path root p)))]
                               [name {:declared p :abs abs}])))
                      sources)]
        (swap! ctx-cache assoc (str root) {:stat stat :ctx ctx})
        ctx))))

(defn source-decls
  "The `:sources` of `<root>/kimun.include.edn` as `{name path}` (paths as declared);
   {} without the file or the key."
  [root]
  (into {} (map (fn [[k v]] [k (:declared v)])) (source-ctx root)))

(defn source-names
  "The names of the sources declared for the project at `root`, sorted."
  [root]
  (vec (sort (keys (source-ctx root)))))

(defn source-named?
  "True when `named-path` is `@name/rest…` AND `name` is a declared `:sources` source of
   the project at `root`. An `@name/…` whose name is not declared is an ordinary path of
   the project, read and written like any other."
  [root named-path]
  (let [{:keys [name]} (parse-source-name named-path)]
    (boolean (and name (contains? (source-ctx root) name)))))

(defn source-info
  "Map of each declared source `name` to `{:exists? bool :declared path}` for the project
   at `root`: whether the declared folder is there."
  [root]
  (into {}
        (map (fn [[name {:keys [abs declared]}]]
               [name {:exists? (boolean (and abs (fs/exists? abs))) :declared declared}]))
        (source-ctx root)))

(defn- real-folder
  "The canonical path of the source folder `abs` as it is now, or nil when it is missing."
  [abs]
  (try (str (fs/real-path (fs/absolutize abs))) (catch Exception _ nil)))

(defn- inside?
  "True when `f`, its links followed, is under the folder `real` and not in a `.git` or
   `.kimun` of it: a link must not reach what a plain path may not."
  [^String real f]
  (when-let [t (try (fs/real-path f) (catch Exception _ nil))]
    (and (str/starts-with? (str t) (str real java.io.File/separator))
         (not-any? #(contains? protected-source-dirs (str/lower-case (str %)))
                   (fs/components (fs/relativize real t))))))

(defn resolve-source-file
  "The `{:abs fs-path :rel \"rest…\"}` the source-named path `named-path` (`@name/rest…`)
   resolves to for the project at `root`, or nil when `name` is not declared or `rest` is
   not confined to the source folder: no `..`, no absolute path, no `.git`/`.kimun` segment,
   and the file's real path (one resolution, not per segment) stays inside the folder, so
   no link — in any segment — can take it out. This is the one place a source name becomes
   a real path; the file list, the readers and the anchors all go through it. Read-only by
   construction: nothing here is ever a write target."
  [root named-path]
  (when-let [{:keys [name rest]} (parse-source-name named-path)]
    (when-let [{:keys [abs]} (get (source-ctx root) name)]
      (let [real (real-folder abs)
            segs (remove #{"" "."} (str/split rest #"/+"))]
        (when (and (seq segs) real
                   (not-any? #{".."} segs)
                   (not-any? #(contains? protected-source-dirs (str/lower-case %)) segs))
          (let [candidate (fs/path abs (str/join "/" segs))]
            (when (and (fs/regular-file? candidate) (inside? real candidate))
              {:abs candidate :rel (str/join "/" segs)})))))))

(defn- source-entries-git
  "The files of the git work tree `real` as git knows them — tracked plus untracked that
   its ignore rules do not exclude, so `.git` never appears — minus `.kimun` and links
   whose target leaves `real`. nil outside a git work tree."
  [^String real]
  (when-let [rels (git/list-files real [".kimun"])]
    (into []
          (keep (fn [rel]
                  (let [f (fs/file real rel)]
                    (when (and (not (re-find #"(^|/)\.git(/|$)" rel))
                               (or (not (fs/sym-link? f))
                                   (and (inside? real f) (fs/regular-file? f))))
                      {:rel rel :file f}))))
          (sort rels))))

(defn- source-entries-walk
  "The files under `real` by a plain walk that never follows a linked directory (a
   `loop -> ..` link cannot cycle it), skipping `.git`/`.kimun` and links whose target
   leaves `real`."
  [^String real]
  (let [out (volatile! (transient []))]
    (letfn [(visit [^java.io.File f prefix-rel]
              (let [nm (.getName f)
                    rel (if (str/blank? prefix-rel) nm (str prefix-rel "/" nm))]
                (when-not (contains? protected-source-dirs (str/lower-case nm))
                  (cond
                    (fs/sym-link? f) (when (and (inside? real f) (fs/regular-file? f))
                                       (vswap! out conj! {:rel rel :file f}))
                    (.isDirectory f) (when-let [cs (.listFiles f)]
                                       (doseq [^java.io.File c cs] (visit c rel)))
                    (.isFile f) (vswap! out conj! {:rel rel :file f})))))]
      (when-let [children (.listFiles (java.io.File. real))]
        (doseq [^java.io.File c children]
          (visit c "")))
      (vec (sort-by :rel (persistent! @out))))))

(defn source-tree
  "One listing of every declared source of the project at `root` that exists:
   `{name [{:rel r :file abs-File} …]}`. A source that is a git work tree is listed by its
   git (what it ignores is not read); any other folder by a walk that never follows linked
   directories. Declared but missing sources are absent (see `source-info`); the listing
   never fails on them."
  [root]
  (into {}
        (keep (fn [[name {:keys [abs]}]]
                (when-let [real (and (fs/directory? abs) (real-folder abs))]
                  [name (or (source-entries-git real) (source-entries-walk real))])))
        (source-ctx root)))

(defn source-files
  "Sorted `@name/rel` paths of every declared, existing source of the project at `root`:
   what the file list adds besides the project's own files."
  [root]
  (vec (sort (mapcat (fn [[name entries]]
                       (map #(str "@" name "/" (:rel %)) entries))
                     (source-tree root)))))

(defn file-of
  "The file `path` names in the project at `root`, whether it exists or not: in the folder of
   a declared source when it is `@name/…` of one (`resolve-source-file`), else under `root`."
  ^java.io.File [root path]
  (if-let [{:keys [abs]} (when (source-named? root path) (resolve-source-file root path))]
    (fs/file abs)
    (java.io.File. (str root) (str path))))

(defn read-source-file
  "The text of the source-named path `named-path` (`@name/…`) for the project at `root`,
   or nil when it cannot be read (undeclared name, missing folder, unreadable file)."
  [root named-path]
  (when-let [{:keys [abs]} (resolve-source-file root named-path)]
    (try (slurp (str abs)) (catch Exception _ nil))))


(defn- workspace-files
  "Working-tree paths of `root` matching a managed glob of `cfg`."
  [root cfg]
  (let [globs (inc/managed-globs cfg)
        managed-rx (map inc/compile-glob globs)
        dirs (distinct (map #(str (fs/path root (glob-dir %))) globs))
        all (for [d dirs :when (fs/exists? d)] (fs/glob d "**"))]
    (->> all
         (mapcat identity)
         (filter fs/regular-file?)
         (map #(str (fs/relativize root (fs/absolutize %))))
         (map inc/normalize-path)
         (filter (fn [p] (some #(re-matches % p) managed-rx)))
         distinct
         (sort-by identity)
         vec)))

(defn- model-bases
  "`{model-path #{base-name}}` over `files` for descriptors declared in `cfg`."
  [root cfg files]
  (let [model-rx (map inc/compile-glob (:models cfg))]
    (into {}
          (keep (fn [p]
                  (when (some #(re-matches % p) model-rx)
                    [p (try
                         (set (:base (edn/read-string (slurp (str (fs/path root p))))))
                         (catch Exception e
                           (err/raise :include/invalid
                                      (str "cannot read model descriptor " p ": " (ex-message e))
                                      {:path p})))])))
          files)))

(defn config-plan
  "`{:root :cfg :plan :files}` for the repo of `ctx`."
  [{:keys [cwd]}]
  (let [root (repo-root {:cwd cwd})
        cfg (load-config root)
        files (workspace-files root cfg)]
    {:root root :cfg cfg :files files
     :plan (inc/plan cfg files {:model-bases (model-bases root cfg files)})}))

(defn findings-summary
  "Counts map `{finding-kind count}`."
  [findings]
  (into (sorted-map) (map (fn [[k v]] [k (count v)])) findings))

(defn managed-block
  "Managed `.gitignore` lines for `cfg`."
  [cfg]
  (let [store-path (get-in cfg [:store :path])]
    (vec
     (concat
      [managed-start]
      (when (and store-path (= :ignore (get-in cfg [:store :git])))
        [(str store-path "/")])
      (when store-path
        [(str store-path "/cache/")])
      (map #(str "!" %) (inc/managed-globs cfg))
      [managed-end]))))

(defn merge-block
  "Replaces managed block inside `.gitignore` content cleanly."
  [content block]
  (let [lines (vec (str/split-lines (str content)))
        start (first (keep-indexed #(when (= %2 managed-start) %1) lines))
        end (first (keep-indexed #(when (= %2 managed-end) %1) lines))
        body (vec block)]
    (if (and start end (<= start end))
      (str (str/join "\n" (concat (subvec lines 0 start) body (subvec lines (inc end)))) "\n")
      (let [prefix (str/replace (str content) #"\s*$" "")]
        (str (if (str/blank? prefix) "" (str prefix "\n"))
             (str/join "\n" body) "\n")))))

(defn hook-path
  "The absolute path of git's `hooks/pre-commit` for the repo at `root`."
  [root]
  (let [p (str/trim (git-out root ["rev-parse" "--git-path" "hooks/pre-commit"]))]
    (str (if (fs/absolute? p) p (fs/path root p)))))

(defn drift
  "What disagrees between `kimun.include.edn` and git for the repo of `ctx`:
   `{:ok? :findings}` (`kimun.include.config/diff`). With `staged?` the staged
   files are compared (the pre-commit check); else the tracked files and the tree."
  [ctx staged?]
  (let [{:keys [root cfg plan files]} (config-plan ctx)
        tracked (if staged? (git-staged root) (git-tracked root))
        kinds (if staged? [:tracked-undeclared :store-tracked] [:declared-not-tracked :tracked-undeclared :declared-missing :store-tracked])
        inputs {:tracked tracked
                :files (if staged? tracked files)
                :store-documents nil}]
    (inc/diff cfg plan inputs kinds)))
