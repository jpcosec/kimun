(ns kimun.cli.main
  "Entry point of the `kimun` CLI (docs/v2/06 §1): takes the command line, runs
   it through `kimun.command.interface/run` with what this base adds, prints one
   envelope on stdout and exits with its code. `run` is the pure-of-process core
   used by the tests; `-main` adds forwarding, printing and
   `System/exit`."
  (:require [kimun.cli.client :as client]
            [kimun.command.interface :as command]
            [kimun.envelope.interface :as env]
            [kimun.out.interface.out :as out]))

(defn- lazy-call
  "Resolves `sym` lazily on demand and invokes it with `args`."
  [sym & call-args]
  (apply (requiring-resolve sym) call-args))

(defn sdk
  "The SDK of the sessions this CLI opens (`kimun.service.sdk/fns`), loaded on first use."
  [ctx]
  (lazy-call 'kimun.service.sdk/fns ctx))

(declare group-names)

(def groups
  "The command groups that need this base, added to the ones of `kimun.command`."
  {"repl"     (fn [sub args opts ctx] (lazy-call 'kimun.cli.repl/dispatch sub args opts ctx))
   "serve"    (fn [sub args opts ctx] (lazy-call 'kimun.http.serve/dispatch sub args opts ctx))
   "resident" (fn [sub args opts ctx]
                (lazy-call 'kimun.cli.lifecycle/dispatch sub args opts (assoc ctx :groups (group-names))))
   "mcp"      (fn [sub args opts ctx] (lazy-call 'kimun.mcp.command/dispatch sub args opts ctx))})

(def base
  "What this base adds to the commands."
  {:sdk 'kimun.service.sdk/fns :groups groups})

(defn group-names
  "Every command group of the CLI."
  []
  (command/group-names base))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting."
  [argv env cwd]
  (command/run argv env cwd base))

(defn -main
  "Prints the envelope of `run` to stdout and exits with its code; forwards
   eligible commands to the per-project resident unless `KIMUN_NO_RESIDENT=1`.
   When the resident fails, stderr says so before running locally. With `--debug`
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
            {:keys [envelope fmt debug]} (run argv env cwd)]
        (when-not (:streamed (meta envelope))
          (println (out/emit envelope fmt)))
        (when-let [t (and debug (:throwable (meta envelope)))]
          (binding [*out* *err*] (.printStackTrace ^Throwable t (java.io.PrintWriter. *out* true))))
        (flush)
        (System/exit (env/exit-code envelope))))))
