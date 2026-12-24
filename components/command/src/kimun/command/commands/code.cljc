(ns kimun.command.commands.code
  "The `kimun code` group: read-only Code Mode (`catalog` and `eval`).
   `eval` runs a Clojure expression inside an isolated SCI worker subprocess
   (`kimun.command.code-mode-worker`) with a hard timeout on the evaluation, counted
   from the moment the worker is loaded (`5000` ms by default, overridden by
   `$KIMUN_CODE_MODE_TIMEOUT_MS`); on timeout the worker and all descendants are forcibly destroyed with zero orphan CPU processes."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.command.args :as args]
            [kimun.command.launch :as launch]
            [kimun.envelope.interface :as env]
            [kimun.code-mode.interface.code-mode :as code-mode])
  (:import [java.io BufferedReader InputStream InputStreamReader OutputStreamWriter]
           [java.lang ProcessBuilder ProcessHandle]
           [java.util.concurrent TimeUnit]))

(def spec
  "Options of the `code` group: none."
  {})

(def ^:private timeout-env-var
  "Environment variable overriding the default Code Mode worker timeout (ms)."
  "KIMUN_CODE_MODE_TIMEOUT_MS")

(def ^:private startup-timeout-ms
  "Milliseconds the worker may take to load its code, before the evaluation timeout starts."
  60000)

(defn- timeout-ms-of
  "Resolves timeout in ms from `env` (`KIMUN_CODE_MODE_TIMEOUT_MS`), defaulting
   to `kimun.face.code-mode/default-timeout-ms`."
  [env]
  (if-let [v (get env timeout-env-var)]
    (let [n (try (Long/parseLong (str/trim (str v))) (catch NumberFormatException _ nil))]
      (if (and n (pos? n))
        n
        (args/usage! "code"
                     (str timeout-env-var " must be a positive integer in ms, got " (pr-str v))
                     {:value v})))
    code-mode/default-timeout-ms))

(defn- clean-env
  "Converts `env` into a plain `{string string}` map for EDN serialization."
  [env]
  (into {} (for [[k v] (or env {}) :when (and k v)] [(str k) (str v)])))

(defn- configure-env!
  "Populates child `ProcessBuilder` environment from `env` and preserves `KIMUN_POD`."
  [^ProcessBuilder pb env]
  (let [pb-env (.environment pb)]
    (doseq [[k v] env]
      (.put pb-env ^String k ^String v))
    (when (and (not (contains? env "KIMUN_POD"))
               (str/blank? (.get pb-env "KIMUN_POD")))
      (when-let [cfg (System/getProperty "babashka.config")]
        (let [pod (fs/path (fs/parent cfg) "pods" "treesitter" "target" "release" "pod-kimun-treesitter")]
          (when (fs/exists? pod)
            (.put pb-env "KIMUN_POD" (str pod))))))))

(defn- drain-stream
  "Starts a daemon thread draining `stream` as UTF-8 text into a promise."
  [^InputStream stream]
  (let [p (promise)]
    (doto (Thread. (fn []
                     (deliver p (try (slurp stream :encoding "UTF-8")
                                     (catch Throwable _ ""))))
                   "kimun-code-worker-io")
      (.setDaemon true)
      (.start))
    p))

(defn- read-worker
  "Starts a daemon thread reading the worker's stdout: `:ready` is delivered
   true at its first line (false when it ends without one), `:out` the rest."
  [^InputStream stream]
  (let [ready (promise)
        out (promise)]
    (doto (Thread. (fn []
                     (try
                       (let [r (BufferedReader. (InputStreamReader. stream "UTF-8"))]
                         (deliver ready (some? (.readLine r)))
                         (deliver out (slurp r)))
                       (catch Throwable _ nil)
                       (finally (deliver ready false) (deliver out ""))))
                   "kimun-code-worker-out")
      (.setDaemon true)
      (.start))
    {:ready ready :out out}))

(defn- kill-process-tree!
  "Forcibly destroys all descendants of `proc` and `proc` itself, waiting for exit."
  [^Process proc]
  (let [descendants (vec (iterator-seq (.iterator (.descendants (.toHandle proc)))))]
    (doseq [^ProcessHandle h descendants]
      (try (.destroyForcibly h) (catch Throwable _ nil)))
    (.destroyForcibly proc)
    (try (.waitFor proc 2000 TimeUnit/MILLISECONDS) (catch Throwable _ nil))
    (doseq [^ProcessHandle h descendants]
      (try (.get (.onExit h) 200 TimeUnit/MILLISECONDS) (catch Throwable _ nil)))))

(defn- write-payload!
  "Writes the EDN request map to child stdin and closes the stream."
  [^Process proc payload]
  (try
    (with-open [w (OutputStreamWriter. (.getOutputStream proc) "UTF-8")]
      (.write w (pr-str payload))
      (.flush w))
    (catch java.io.IOException _ nil)))

(defn- run-worker!
  "Evaluates `code` in a terminable `kimun.command.code-mode-worker` child process."
  [code {:keys [env cwd sdk-var]}]
  (let [env' (clean-env env)
        timeout-ms (timeout-ms-of env')
        pb (ProcessBuilder. ^java.util.List (launch/command 'kimun.command.code-mode-worker []))
        _ (configure-env! pb env')
        proc (.start pb)
        {ready :ready out-p :out} (read-worker (.getInputStream proc))
        err-p (drain-stream (.getErrorStream proc))]
    (write-payload! proc {:code code :cwd (str cwd) :env env' :sdk sdk-var})
    (cond
      (= ::starting (deref ready startup-timeout-ms ::starting))
      (do
        (kill-process-tree! proc)
        (env/failure :code-mode/worker-failed
                     (str "code worker did not start within " startup-timeout-ms " ms")
                     {:startup-timeout-ms startup-timeout-ms}
                     3))

      (not (.waitFor proc timeout-ms TimeUnit/MILLISECONDS))
      (do
        (kill-process-tree! proc)
        (env/failure :code-mode/timeout
                     (str "code evaluation exceeded " timeout-ms " ms timeout and was terminated")
                     {:timeout-ms timeout-ms}
                     3))

      :else
      (let [out-s (str/trim (or (deref out-p 1000 "") ""))
            err-s (str/trim (or (deref err-p 1000 "") ""))
            parsed (when (seq out-s)
                     (try (edn/read-string out-s)
                          (catch Throwable _ nil)))]
        (if (and (map? parsed) (contains? parsed :ok))
          parsed
          (env/failure :code-mode/worker-failed
                       (str "code worker failed with exit " (.exitValue proc)
                            (when (seq err-s) (str ": " err-s)))
                       {:exit (.exitValue proc) :stderr err-s}
                       3))))))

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
  (run-worker! (first args) ctx))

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
