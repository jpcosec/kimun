(ns kimun.capabilities.interface
  "Public interface of the `capabilities` component (`T7`, `D5`, `D8`): the MCP
   `tools/list` projection of a `CapabilityProvider`, its read-only write guard, and the
   REPL `what-if`."
  (:require [kimun.capabilities.core :as caps]
            [kimun.ontology-bridge.interface :as bridge]))

(defn provider->mcp-tools "Delegates to `kimun.capabilities.core/provider->mcp-tools`." [& args] (apply caps/provider->mcp-tools args))
(defn invoke-provider-tool "Delegates to `kimun.capabilities.core/invoke-provider-tool`." [& args] (apply caps/invoke-provider-tool args))

(defn what-if
  "Pure in-memory REPL dry-run (`T8`): evaluates `candidate` over immutable `db`
   without touching disk, returning `{:dry-run true :conforms :violations :lost :diff :db}`."
  [& args]
  (apply bridge/what-if args))
