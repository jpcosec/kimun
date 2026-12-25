(ns kimun.code-worker.core
  "The process of `kimun code eval` (`-m kimun.code-worker.core`): reads one EDN request
   `{:code :cwd :env :sdk :socket :eval}` from stdin, writes `ready`, evaluates it
   (`kimun.command.interface/evaluate-code`) and writes one EDN result envelope to stdout."
  (:require [clojure.edn :as edn]
            [kimun.kernel.interface.err :as err]
            [kimun.command.interface :as command]
            [kimun.envelope.interface :as env]
            [kimun.errors.interface.errors :as errors]))

(defn- read-payload
  "Decodes the EDN request `raw`."
  [raw]
  (try
    (edn/read-string raw)
    (catch Throwable e
      (err/raise :code-mode/syntax (str "invalid worker EDN payload: " (ex-message e)) {}))))

(defn -main
  "Reads one EDN request from stdin, loads the code it needs, writes the line `ready` (the
   caller's timeout counts from there) and then one EDN envelope to stdout."
  [& _args]
  (let [stdout *out*]
    (binding [*out* *err*]
      (let [request (errors/wrap
                     (fn []
                       (let [payload (read-payload (slurp *in*))]
                         (command/load-code-eval)
                         (when (and (map? payload) (not (:socket payload)))
                           (run! require (command/code-namespaces (:code payload) (:sdk payload))))
                         (env/ok "code eval" {:data payload}))))
            _ (do (.write ^java.io.Writer stdout "ready\n")
                  (.flush ^java.io.Writer stdout))
            envelope (if (:ok request)
                       (errors/wrap #(command/evaluate-code (:data request)))
                       request)]
        (.write ^java.io.Writer stdout (str (pr-str envelope) "\n"))
        (.flush ^java.io.Writer stdout)
        (System/exit (env/exit-code envelope))))))
