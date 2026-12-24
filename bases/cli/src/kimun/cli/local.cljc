(ns kimun.cli.local
  "The commands run by this process instead of the service: what the client itself answers
   (`resident`), and the fallback when there is no service to forward to. Loaded on first
   use; what comes from the other bases waits in `kimun.cli.adapters` until a command asks."
  (:require [kimun.cli.lifecycle :as lifecycle]
            [kimun.command.interface :as command]))

(declare group-names)

(defn- adapter
  "The function `sym` of `kimun.cli.adapters`, loaded when it is called."
  [sym]
  (fn [& args] (apply (requiring-resolve sym) args)))

(def groups
  "The command groups that need a base, added to the ones of `kimun.command`."
  {"serve"    (adapter 'kimun.cli.adapters/serve)
   "resident" (fn [sub args opts ctx]
                (lifecycle/dispatch sub args opts (assoc ctx :groups (group-names))))
   "mcp"      (adapter 'kimun.cli.adapters/mcp)})

(def base
  "What this process adds to the commands."
  {:sdk 'kimun.cli.adapters/sdk :groups groups})

(defn group-names
  "Every command group of the CLI."
  []
  (command/group-names base))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting."
  [argv env cwd]
  (command/run argv env cwd base))
