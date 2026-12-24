(ns kimun.service.in-process
  "What a test of the commands runs them with, in its own process: the commands with what the
   service adds to them, and no socket. The CLI itself only forwards."
  (:require [kimun.command.interface :as command]
            [kimun.service.core :as service]))

(defn run
  "Runs `argv` with environment map `env` and working directory `cwd`; returns
   `{:envelope e :fmt fmt}` without printing or exiting."
  [argv env cwd]
  (command/run argv env cwd service/base))

(defn group-names
  "Every command group of the CLI."
  []
  (command/group-names service/base))
