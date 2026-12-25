(ns kimun.command.commands.include
  "The `kimun include` group (docs/v2/13): a repo's `kimun.include.edn` declares
   what Kimun declarations/documents the repo versions in git. `check` diffs
   `kimun.include.edn` against git and the working tree without opening any
   legacy store; `gitignore` maintains the managed `.gitignore` block; `hook`
   installs the pre-commit check."
  (:require [clojure.string :as str]
            [kimun.envelope.interface :as env]
            [kimun.kernel.interface.err :as err]
            [kimun.include.interface :as ops-include]))

(def spec
  "Options of the `include` group (merged by `kimun.command.core`)."
  {:staged    {:desc "Check the staged set instead of the whole index (pre-commit)" :coerce :boolean}
   :write     {:desc "Write the managed block into .gitignore (default: print it)" :coerce :boolean}
   :install   {:desc "Install the pre-commit hook" :coerce :boolean}
   :uninstall {:desc "Remove the pre-commit hook" :coerce :boolean}})

(defn- no-args!
  "Rejects unexpected positional args on `include` subcommands."
  [args sub]
  (when (seq args)
    (err/raise :cli/usage (str "`include " sub "` takes no positional arguments") {:group "include" :subcommand sub})))

(defn check
  "`include check [--staged]`: diffs `kimun.include.edn` against ops-include/git and the working
   tree without opening a legacy store. Fails `:include/drift` (exit 3) on findings."
  [args opts ctx]
  (no-args! args "check")
  (let [staged? (:staged opts)
        {:keys [ok? findings]} (ops-include/drift ctx staged?)]
    (if ok?
      (env/ok "include check" {:data {:ok true :staged? (boolean staged?) :findings (ops-include/findings-summary findings)}})
      (env/failure :include/drift
                   (str "the declaration and ops-include/git disagree: "
                        (str/join ", " (map (fn [[k v]] (str (count v) " " (name k))) (remove (comp empty? val) findings))))
                   {:staged? (boolean staged?) :findings (ops-include/findings-summary findings) :paths findings}
                   3))))

(defn gitignore
  "`include gitignore [--write]`: prints or updates the managed `.gitignore` block."
  [args opts ctx]
  (no-args! args "gitignore")
  (let [block (ops-include/update-gitignore! ctx (:write opts))]
    (env/ok "include gitignore" {:data {:path ".gitignore"
                                        :written? (boolean (:write opts))
                                        :block (str/join "\n" block)
                                        :lines block}})))

(defn hook
  "`include hook --install|--uninstall`: installs or removes the pre-commit hook."
  [args opts ctx]
  (no-args! args "hook")
  (let [root (ops-include/repo-root ctx)
        inst (:install opts)
        uninst (:uninstall opts)]
    (when (= (boolean inst) (boolean uninst))
      (err/raise :cli/usage "pass one of --install or --uninstall" {:group "include" :subcommand "hook"}))
    (env/ok "include hook" {:data (if inst (ops-include/install-hook! root) (ops-include/uninstall-hook! root))})))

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
    (env/failure :cli/usage
                 (str (if sub (str "unknown subcommand `include " sub "`") "missing subcommand for `include`")
                      "; expected one of: " (str/join ", " (sort (keys commands))))
                 {:group "include" :subcommand sub :known (vec (sort (keys commands)))}
                 6)))
