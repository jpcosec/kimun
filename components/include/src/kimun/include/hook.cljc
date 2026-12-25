(ns kimun.include.hook
  "What `kimun include` writes in a repository: the pre-commit hook and the managed
   `.gitignore` block."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.include.core :as core]))

(def ^:private hook-marker "# kimun include hook (managed)")
(def ^:private hook-prev "pre-commit.kimun-prev")
(defn- prev-path
  "Backup path for a chained pre-existing hook."
  [hp]
  (str hp ".kimun-prev"))

(defn- hook-script
  "Shell script for the managed pre-commit hook.

   The script runs under `/bin/sh`, so it calls `git`, not this namespace's alias: it used to
   interpolate `ops-include/git` (the Clojure alias) as if it were a command, and the hook then
   failed with `ops-include/git: not found` and, with `set -e`, blocked every commit
   (probed 2026-12-13)."
  []
  (str "#!/bin/sh\n"
       hook-marker "\n"
       "# Managed by `kimun include hook`: rejects staged changes that drift from " core/include-file ".\n"
       "set -e\n"
       "root=\"$(git rev-parse --show-toplevel)\"\n"
       "# The checkout keeps `bin/kimun`; any other project has `kimun` on PATH or KIMUN_BIN.\n"
       "if [ -x \"$root/bin/kimun\" ]; then bin=\"$root/bin/kimun\"; else\n"
       "  bin=\"${KIMUN_BIN:-$(command -v kimun || true)}\"\n"
       "fi\n"
       "if [ -z \"$bin\" ]; then echo \"kimun include hook: no kimun on PATH and KIMUN_BIN is unset\" >&2; exit 1; fi\n"
       "\"$bin\" include check --staged\n"
       "prev=\"$(git rev-parse --git-path hooks/" hook-prev ")\"\n"
       "if [ -x \"$prev\" ]; then exec \"$prev\" \"$@\"; fi\n"))

(defn- executable?
  "True when `p` is an executable regular file."
  [p]
  (and (fs/regular-file? p) (fs/executable? p)))

(defn install-hook!
  "Installs the managed pre-commit hook in `root`, chaining any existing foreign hook.
   Returns `{:path :installed :chained}`."
  [root]
  (let [hp (core/hook-path root)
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
    {:path hp :installed true :chained (fs/exists? prev)}))

(defn uninstall-hook!
  "Removes the managed pre-commit hook from `root` and restores any chained hook.
   Returns `{:path :installed …}`."
  [root]
  (let [hp (core/hook-path root)
        prev (prev-path hp)
        ours? (and (fs/regular-file? hp) (str/includes? (slurp hp) hook-marker))]
    (cond
      (not (fs/exists? hp)) {:path hp :installed false :restored false}
      (not ours?) {:path hp :installed false :ours? false
                                                 :note "the existing pre-commit hook is not managed by kimun; left untouched"}
      :else (do (fs/delete hp)
                (if (fs/exists? prev)
                  (do (fs/move prev hp {:replace-existing true})
                      {:path hp :installed false :restored true})
                  {:path hp :installed false :restored false})))))

(defn update-gitignore!
  "The managed block of the repository of `ctx`, written into its `.gitignore` when `write?`;
   returns its lines."
  [ctx write?]
  (let [{:keys [root cfg]} (core/config-plan ctx)
        block (core/managed-block cfg)
        f (fs/path root ".gitignore")
        existing (if (fs/regular-file? f) (slurp (str f)) "")]
    (when write? (spit (str f) (core/merge-block existing block)))
    block))
