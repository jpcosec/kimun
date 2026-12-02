(ns kimun.face.cli.commands.include
  "The `kimun include` group (docs/v2/13): a repo's `kimun.include.edn` declares
   what Kimun declarations/documents the repo versions in git. `check` diffs
   `kimun.include.edn` against git and the working tree without opening any
   legacy store; `gitignore` maintains the managed `.gitignore` block; `hook`
   installs the pre-commit check."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.face.cli.out :as out]
            [kimun.kernel.base.err :as err]
            [kimun.lib.declare.include :as inc]))

(def spec
  "Options of the `include` group (merged by `kimun.face.cli.main`)."
  {:staged    {:desc "Check the staged set instead of the whole index (pre-commit)" :coerce :boolean}
   :write     {:desc "Write the managed block into .gitignore (default: print it)" :coerce :boolean}
   :install   {:desc "Install the pre-commit hook" :coerce :boolean}
   :uninstall {:desc "Remove the pre-commit hook" :coerce :boolean}})

(def ^:private managed-start "# >>> kimun include (managed) >>>")
(def ^:private managed-end "# <<< kimun include <<<")
(def ^:private hook-marker "# kimun include hook (managed)")
(def ^:private hook-prev "pre-commit.kimun-prev")
(def ^:private include-file "kimun.include.edn")

(defn- git
  "Runs `git ARGS...` in `root`; returns `{:exit :out :err}`."
  [root args]
  (apply process/shell {:out :string :err :string :continue true :dir (str root)} "git" args))

(defn- git-out
  "The stdout of `git ARGS...` in `root`; raises `:include/invalid` when git fails."
  [root args]
  (let [r (git root args)]
    (when-not (zero? (:exit r))
      (err/raise :include/invalid
                 (str "git " (str/join " " args) " failed in " root ": " (str/trim (str (:err r))))
                 {}))
    (:out r)))

(defn- repo-root
  "The git top level for `ctx`; raises `:include/invalid` when outside a repo."
  [{:keys [cwd]}]
  (let [r (git cwd ["rev-parse" "--show-toplevel"])]
    (when-not (zero? (:exit r))
      (err/raise :include/invalid (str "not inside a git repository: " cwd) {:cwd (str cwd)}))
    (str/trim (str (:out r)))))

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

(defn- git-tracked
  "Paths git tracks relative to `root`."
  [root]
  (split-z (git-out root ["ls-files" "-z"])))

(defn- git-staged
  "Staged added/copied/modified/renamed paths relative to `root`."
  [root]
  (split-z (git-out root ["diff" "--cached" "--name-only" "--diff-filter=ACMR" "-z"])))

(defn- glob-dir
  "Directory prefix of `glob` before its first wildcard."
  [glob]
  (let [idxs (keep (fn [c] (str/index-of glob c)) ["*" "?"])
        idx (when (seq idxs) (apply min idxs))
        cut (if (number? idx) (subs glob 0 idx) glob)
        slash (str/last-index-of cut "/")]
    (if slash (subs cut 0 slash) "")))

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

(defn- config-plan
  "`{:root :cfg :plan :files}` for the repo of `ctx`."
  [{:keys [cwd]}]
  (let [root (repo-root {:cwd cwd})
        cfg (load-config root)
        files (workspace-files root cfg)]
    {:root root :cfg cfg :files files
     :plan (inc/plan cfg files {:model-bases (model-bases root cfg files)})}))

(defn- findings-summary
  "Counts map `{finding-kind count}`."
  [findings]
  (into (sorted-map) (map (fn [[k v]] [k (count v)])) findings))

(defn- no-args!
  "Rejects unexpected positional args on `include` subcommands."
  [args sub]
  (when (seq args)
    (err/raise :cli/usage (str "`include " sub "` takes no positional arguments") {:group "include" :subcommand sub})))

(defn check
  "`include check [--staged]`: diffs `kimun.include.edn` against git and the working
   tree without opening a legacy store. Fails `:include/drift` (exit 3) on findings."
  [args opts ctx]
  (no-args! args "check")
  (let [{:keys [root cfg plan files]} (config-plan ctx)
        staged? (:staged opts)
        tracked (if staged? (git-staged root) (git-tracked root))
        kinds (if staged? [:tracked-undeclared :store-tracked] [:declared-not-tracked :tracked-undeclared :declared-missing :store-tracked])
        inputs {:tracked tracked
                :files (if staged? tracked files)
                :store-documents nil}
        {:keys [ok? findings]} (inc/diff cfg plan inputs kinds)]
    (if ok?
      (out/ok "include check" {:data {:ok true :staged? (boolean staged?) :findings (findings-summary findings)}})
      (out/failure :include/drift
                   (str "the declaration and git disagree: "
                        (str/join ", " (map (fn [[k v]] (str (count v) " " (name k))) (remove (comp empty? val) findings))))
                   {:staged? (boolean staged?) :findings (findings-summary findings) :paths findings}
                   3))))

(defn- managed-block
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

(defn- merge-block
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

(defn gitignore
  "`include gitignore [--write]`: prints or updates the managed `.gitignore` block."
  [args opts ctx]
  (no-args! args "gitignore")
  (let [{:keys [root cfg]} (config-plan ctx)
        block (managed-block cfg)
        f (fs/path root ".gitignore")
        existing (if (fs/regular-file? f) (slurp (str f)) "")]
    (when (:write opts) (spit (str f) (merge-block existing block)))
    (out/ok "include gitignore" {:data {:path ".gitignore"
                                        :written? (boolean (:write opts))
                                        :block (str/join "\n" block)
                                        :lines block}})))

(defn- hook-path
  "Path to git's `hooks/pre-commit` for `root`."
  [root]
  (let [p (str/trim (git-out root ["rev-parse" "--git-path" "hooks/pre-commit"]))]
    (str (if (fs/absolute? p) p (fs/path root p)))))

(defn- prev-path
  "Backup path for a chained pre-existing hook."
  [hp]
  (str hp ".kimun-prev"))

(defn- hook-script
  "Shell script for the managed pre-commit hook."
  []
  (str "#!/bin/sh\n"
       hook-marker "\n"
       "# Managed by `kimun include hook`: rejects staged changes that drift from " include-file ".\n"
       "set -e\n"
       "root=\"$(git rev-parse --show-toplevel)\"\n"
       "\"$root/bin/kimun\" include check --staged\n"
       "prev=\"$(git rev-parse --git-path hooks/" hook-prev ")\"\n"
       "if [ -x \"$prev\" ]; then exec \"$prev\" \"$@\"; fi\n"))

(defn- executable?
  "True when `p` is an executable regular file."
  [p]
  (and (fs/regular-file? p) (fs/executable? p)))

(defn- install-hook!
  "Installs the managed pre-commit hook in `root`, chaining any existing foreign hook."
  [root]
  (let [hp (hook-path root)
        content (when (fs/regular-file? hp) (slurp hp))
        prev (prev-path hp)]
    (when (and content (not (str/includes? content hook-marker)))
      (when (fs/exists? prev)
        (err/raise :include/invalid (str "cannot chain the existing hook: " prev " already exists") {:path prev}))
      (when-not (executable? hp)
        (err/raise :include/invalid (str "cannot chain " hp ": it is not an executable regular file") {:path hp}))
      (fs/copy hp prev)
      (fs/set-posix-file-permissions prev "rwxr-xr-x"))
    (some-> (fs/parent hp) fs/create-dirs)
    (spit hp (hook-script))
    (fs/set-posix-file-permissions hp "rwxr-xr-x")
    (out/ok "include hook" {:data {:path hp :installed true :chained (fs/exists? prev)}})))

(defn- uninstall-hook!
  "Removes the managed pre-commit hook from `root` and restores any chained hook."
  [root]
  (let [hp (hook-path root)
        prev (prev-path hp)
        ours? (and (fs/regular-file? hp) (str/includes? (slurp hp) hook-marker))]
    (cond
      (not (fs/exists? hp)) (out/ok "include hook" {:data {:path hp :installed false :restored false}})
      (not ours?) (out/ok "include hook" {:data {:path hp :installed false :ours? false
                                                 :note "the existing pre-commit hook is not managed by kimun; left untouched"}})
      :else (do (fs/delete hp)
                (if (fs/exists? prev)
                  (do (fs/move prev hp {:replace-existing true})
                      (out/ok "include hook" {:data {:path hp :installed false :restored true}}))
                  (out/ok "include hook" {:data {:path hp :installed false :restored false}}))))))

(defn hook
  "`include hook --install|--uninstall`: installs or removes the pre-commit hook."
  [args opts ctx]
  (no-args! args "hook")
  (let [root (repo-root ctx)
        inst (:install opts)
        uninst (:uninstall opts)]
    (when (= (boolean inst) (boolean uninst))
      (err/raise :cli/usage "pass one of --install or --uninstall" {:group "include" :subcommand "hook"}))
    (if inst (install-hook! root) (uninstall-hook! root))))

(def commands
  "Subcommand name -> handler fn `(fn [args opts ctx] envelope)`."
  {"check" check
   "gitignore" gitignore
   "hook" hook})

(defn dispatch
  "Runs subcommand `sub` of the `include` group (`check`, `gitignore`, or `hook`)."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (out/failure :cli/usage
                 (str (if sub (str "unknown subcommand `include " sub "`") "missing subcommand for `include`")
                      "; expected one of: " (str/join ", " (sort (keys commands))))
                 {:group "include" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
