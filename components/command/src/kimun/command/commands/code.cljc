(ns kimun.command.commands.code
  "The `kimun code` group: read-only Code Mode (`catalog` and `eval`).
   `eval` runs a Clojure expression inside an isolated SCI worker subprocess
   (`kimun.command.code-mode-worker`) with a hard timeout on the evaluation, counted
   from the moment the worker is loaded (`5000` ms by default, overridden by
   `$KIMUN_CODE_MODE_TIMEOUT_MS`); on timeout the worker and all descendants are forcibly destroyed with zero orphan CPU processes."
  (:require [kimun.command.args :as args]
            [kimun.envelope.interface :as env]
            [kimun.code-mode.interface.code-mode :as code-mode]))

(def spec
  "Options of the `code` group: none."
  {})

(defn- clean-env
  "Converts `env` into a plain `{string string}` map for EDN serialization."
  [env]
  (into {} (for [[k v] (or env {}) :when (and k v)] [(str k) (str v)])))

(defn- failure
  "A `code eval` failure of type `type`."
  [type message data]
  (env/failure type message data 3))

(defn- evaluate
  "The envelope of evaluating `code` in a worker."
  [code {:keys [env cwd sdk-var service]}]
  (let [env' (clean-env env)
        timeout-ms (or (code-mode/timeout-ms-of env')
                       (let [v (get env' code-mode/timeout-env-var)]
                         (args/usage! "code"
                                      (str code-mode/timeout-env-var " must be a positive integer in ms, got " (pr-str v))
                                      {:value v})))
        {:keys [status result exit stderr startup-timeout-ms]}
        (code-mode/run-worker! {:worker 'kimun.command.code-mode-worker
                                :code code :env env' :cwd cwd :sdk sdk-var
                                :service service :timeout-ms timeout-ms})]
    (case status
      :done result
      :timeout (failure :code-mode/timeout
                        (str "code evaluation exceeded " timeout-ms " ms timeout and was terminated")
                        {:timeout-ms timeout-ms})
      :not-started (failure :code-mode/worker-failed
                            (str "code worker did not start within " startup-timeout-ms " ms")
                            {:startup-timeout-ms startup-timeout-ms})
      :failed (failure :code-mode/worker-failed
                       (str "code worker failed with exit " exit (when (seq stderr) (str ": " stderr)))
                       {:exit exit :stderr stderr}))))

(defn catalog-cmd
  "`kimun code catalog`: returns the read-only Code Mode SDK catalog."
  [args _opts _ctx]
  (when (seq args)
    (args/usage! "code" "catalog" "`kimun code catalog` takes no positional arguments" {:extra args}))
  (env/ok "code catalog" {:data code-mode/catalog}))

(defn eval-cmd
  "`kimun code eval CODE`: evaluates Clojure `CODE` in an isolated read-only SCI
   subprocess with `sdk/*` and a hard timeout (`$KIMUN_CODE_MODE_TIMEOUT_MS` or 5000 ms)."
  [args _opts ctx]
  (when-not (= 1 (count args))
    (args/usage! "code" "eval" "`kimun code eval CODE` needs exactly one CODE expression (pass `--` before expressions starting with `-`)" {:args args}))
  (evaluate (first args) ctx))

(def commands
  "Subcommand name → command fn `(fn [args opts ctx] envelope)`."
  {"catalog" catalog-cmd
   "eval" eval-cmd})

(defn dispatch
  "Runs subcommand `sub` of the `code` group; missing or unknown subcommand is `cli/usage`."
  [sub args opts ctx]
  (if-let [f (get commands sub)]
    (f (vec args) opts ctx)
    (args/usage! "code" sub
                 (str "unknown `code` command: " (or sub "(none)") "; known: catalog, eval")
                 {:group "code" :subcommand sub :known ["catalog" "eval"]})))
