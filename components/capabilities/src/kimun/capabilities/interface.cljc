(ns kimun.capabilities.interface
  "Public interface of the `capabilities` component (`T7`, `T8`, `D5`, `D8`):
   unified `CapabilityProvider` composition, MCP `tools/list` JSON Schema
   derivation, read-only Code Mode projection, write guards, and REPL `what-if`
   / `accept-what-if!`."
  (:require [kimun.base.interface.err :as err]
            [kimun.capabilities.core :as caps]
            [kimun.ontology-bridge.interface :as bridge]
            [kimun.workspace-io.interface.activity :as activity]))

(defn normalize-capability "Delegates to `kimun.capabilities.core/normalize-capability`." [& args] (apply caps/normalize-capability args))
(defn make-catalog-provider "Delegates to `kimun.capabilities.core/make-catalog-provider`." [& args] (apply caps/make-catalog-provider args))
(defn merge-providers "Delegates to `kimun.capabilities.core/merge-providers`." [& args] (apply caps/merge-providers args))
(defn provider->mcp-tools "Delegates to `kimun.capabilities.core/provider->mcp-tools`." [& args] (apply caps/provider->mcp-tools args))
(defn provider->code-mode-entries "Delegates to `kimun.capabilities.core/provider->code-mode-entries`." [& args] (apply caps/provider->code-mode-entries args))
(defn invoke-provider-tool "Delegates to `kimun.capabilities.core/invoke-provider-tool`." [& args] (apply caps/invoke-provider-tool args))

(defn what-if
  "Pure in-memory REPL dry-run (`T8`): evaluates `candidate` over immutable `db`
   without touching disk, returning `{:dry-run true :conforms :violations :lost :diff :db}`."
  [& args]
  (apply bridge/what-if args))

(defn accept-what-if!
  "Persists an accepted `what-if` result via `workspace-io/activity/record-write!`
   so `revert!` undoes it cleanly. Refuses non-conforming results (`:what-if/rejected`)
   without writing any file."
  [root what-if-result writes opts]
  (when-not (:conforms what-if-result)
    (err/raise :what-if/rejected
               "cannot accept non-conforming what-if result"
               {:violations (:violations what-if-result)
                :lost (:lost what-if-result)}))
  (let [res (activity/record-write!
             root
             writes
             (merge {:op :accept-what-if! :actor "kimun-repl"} opts))
        act (or (:activity res) res)]
    {:accepted true
     :activity act
     :diff (:diff what-if-result)
     :lost (:lost what-if-result)}))
