(ns kimun.cli.adapters
  "What this process runs of the other bases when there is no service: `serve`, `mcp` and the
   SDK. `kimun.cli.local` loads it on first use, so a command that needs none of them starts
   without their code."
  (:require [kimun.http.serve :as http-serve]
            [kimun.mcp.command :as mcp-command]
            [kimun.service.sdk :as service-sdk]))

(defn serve
  "`kimun serve`."
  [sub args opts ctx]
  (http-serve/dispatch sub args opts ctx))

(defn mcp
  "`kimun mcp`."
  [sub args opts ctx]
  (mcp-command/dispatch sub args opts ctx))

(defn sdk
  "The SDK of the sessions opened by this process."
  [ctx]
  (service-sdk/fns ctx))
