(ns kimun.cli.main
  "Entry point of the `kimun` CLI (docs/v2/06 §1): takes the command line, forwards
   it to the service of the project or runs it through `kimun.cli.local`, prints one
   envelope on stdout and exits with its code. `run` is the pure-of-process core
   used by the tests; `-main` adds forwarding, printing and
   `System/exit`."
  (:require [kimun.cli.client :as client]
            [kimun.envelope.interface :as env]
            [kimun.out.interface.out :as out]))

(defn- lazy-call
  "Resolves `sym` lazily on demand and invokes it with `args`."
  [sym & call-args]
  (apply (requiring-resolve sym) call-args))

(defn group-names
  "Every command group of the CLI."
  []
  (lazy-call 'kimun.cli.local/group-names))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting."
  [argv env cwd]
  (lazy-call 'kimun.cli.local/run argv env cwd))

(defn -main
  "Prints the envelope of `run` to stdout and exits with its code; forwards
   eligible commands to the per-project resident unless `KIMUN_NO_RESIDENT=1`.
   When the resident fails, stderr says so before running locally. What a stream
   command wrote was already printed as it arrived. With `--debug`
   the stacktrace of a failure goes to stderr. An envelope whose
   metadata says `:streamed` already wrote its output and is not printed."
  [& argv]
  (let [env (System/getenv)
        cwd (System/getProperty "user.dir")
        fwd (client/try-forward argv env cwd)]
    (if (:forwarded fwd)
      (do
        (when (and (not (:streamed fwd)) (some? (:output fwd)))
          (println (:output fwd))
          (flush))
        (when-let [err (:err fwd)]
          (binding [*out* *err*]
            (print err)
            (flush)))
        (System/exit (:exit fwd)))
      (let [_ (when-let [why (:failure fwd)]
                (binding [*out* *err*]
                  (println (str "kimun: the resident could not answer (" why "); running locally"))
                  (flush)))
            {:keys [envelope fmt debug]} (if-let [input (:input fwd)]
                                           (with-in-str input (run argv env cwd))
                                           (run argv env cwd))]
        (when-not (:streamed (meta envelope))
          (println (out/emit envelope fmt)))
        (when-let [t (and debug (:throwable (meta envelope)))]
          (binding [*out* *err*] (.printStackTrace ^Throwable t (java.io.PrintWriter. *out* true))))
        (flush)
        (System/exit (env/exit-code envelope))))))
