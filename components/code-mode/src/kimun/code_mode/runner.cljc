(ns kimun.code-mode.runner
  "A Code Mode evaluation in a worker process: it is started, fed its request, read and, past
   its time, killed. In the service the worker asks it for what the `sdk/*` functions read,
   and waiting for the worker leaves the execution turn free."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.code-mode.process :as process]
            [kimun.host.interface :as host])
  (:import [java.io BufferedReader InputStream InputStreamReader OutputStreamWriter]
           [java.util.concurrent TimeUnit]))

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

(defn- write-payload!
  "Writes the EDN request map to child stdin and closes the stream."
  [^Process proc payload]
  (try
    (with-open [w (OutputStreamWriter. (.getOutputStream proc) "UTF-8")]
      (.write w (pr-str payload))
      (.flush w))
    (catch java.io.IOException _ nil)))

(defn- exited?
  "True when `proc` ends within `timeout-ms` of evaluation: what `waited` says it spent
   waiting for the turn of the service is not counted."
  [^Process proc timeout-ms waited]
  (loop [allowed timeout-ms
         counted 0]
    (or (.waitFor proc allowed TimeUnit/MILLISECONDS)
        (let [now (waited)]
          (if (> now counted)
            (recur (- now counted) now)
            false)))))

(defn- outcome
  "Waits for the started worker `proc` and tells how it ended (`run-worker!`)."
  [^Process proc ready out-p err-p timeout-ms waited]
  (cond
    (= ::starting (deref ready process/startup-timeout-ms ::starting))
    (do (process/kill-process-tree! proc)
        {:status :not-started :startup-timeout-ms process/startup-timeout-ms})

    (not (exited? proc timeout-ms waited))
    (do (process/kill-process-tree! proc)
        {:status :timeout})

    :else
    (let [out-s (str/trim (or (deref out-p 1000 "") ""))
          err-s (str/trim (or (deref err-p 1000 "") ""))
          parsed (when (seq out-s)
                   (try (edn/read-string out-s)
                        (catch Throwable _ nil)))]
      (if (and (map? parsed) (contains? parsed :ok))
        {:status :done :result parsed}
        {:status :failed :exit (.exitValue proc) :stderr err-s}))))

(defn run-worker!
  "Evaluates `:code` in a new process running `-main` of `:worker` (a namespace), for the
   caller of `:env` and `:cwd` with the SDK var `:sdk`, the evaluation limited to
   `:timeout-ms`. `:service`, when the service runs it, is what the worker asks and what is
   released while waiting. Returns `{:status :done :result envelope}`, `{:status :timeout}`,
   `{:status :not-started :startup-timeout-ms n}` or `{:status :failed :exit n :stderr s}`."
  [{:keys [worker code env cwd sdk service timeout-ms]}]
  (let [pb (ProcessBuilder. ^java.util.List (host/launch-command worker []))
        _ (configure-env! pb env)
        clock (when-let [start (:clock service)] (start))]
    (try
      (let [proc (.start pb)
            {ready :ready out-p :out} (read-worker (.getInputStream proc))
            err-p (drain-stream (.getErrorStream proc))]
        (write-payload! proc (cond-> {:code code :cwd (str cwd) :env env :sdk sdk}
                               (:socket service) (assoc :socket (:socket service) :eval (:id clock))))
        (host/off-turn
         service
         #(outcome proc ready out-p err-p timeout-ms (or (:waited clock) (constantly 0)))))
      (finally
        (when-let [done (:done clock)] (done))))))
