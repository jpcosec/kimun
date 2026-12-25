(ns kimun.capabilities.core
  "`CapabilityProvider` helpers (`T7`, `D5`, `D8`): normalizes capability
   descriptors, projects JSON Schemas for MCP `tools/list`, and enforces the
   read-only write guard."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.kernel.interface.schema :as schema]
            [kimun.contract.interface :as contracts]))

(defn normalize-capability
  "Normalizes a catalog entry or capability descriptor into the canonical
   `CapabilityProvider` descriptor shape with `:name`, `:doc`, `:read-only?`,
   `:effect`, `:input-schema`, and `:output-schema`."
  [e]
  (let [ro? (if (contains? e :read-only?) (boolean (:read-only? e)) (boolean (get e :read-only true)))]
    {:name (:name e)
     :doc (or (:doc e) (:description e) "")
     :signature (:signature e)
     :category (or (:category e) "general")
     :read-only? ro?
     :effect (or (:effect e) (if ro? :read :write))
     :input-schema (or (:input-schema e) [:map])
     :output-schema (or (:output-schema e) :any)
     :example (:example e)}))

(defn provider->mcp-tools
  "Projects every capability of `provider` into MCP `tools/list` tool maps,
   deriving JSON Schemas via `kimun.kernel.interface.schema/schema->json-schema`."
  [provider]
  (mapv (fn [cap]
          (let [c (normalize-capability cap)
                js (schema/schema->json-schema (:input-schema c))]
            {:name (if (re-matches #"[A-Za-z0-9_]+" (:name c))
                     (:name c)
                     (str "kimun_cap_" (str/replace (:name c) #"[^A-Za-z0-9_]" "_")))
             :description (:doc c)
             :inputSchema js
             :read-only (:read-only? c)
             :effect (:effect c)
             :provider provider
             :capability (:name c)}))
        (contracts/provider-capabilities provider)))

(defn invoke-provider-tool
  "Invokes a `CapabilityProvider`-backed MCP tool map, enforcing `D5` read-only
   mode when `(:read-only? ctx)` is true."
  [tool arguments ctx]
  (when (and (:read-only? ctx) (not (:read-only tool)))
    (err/raise :mcp/read-only
               (str "tool `" (:name tool) "` writes and is blocked in read-only mode")
               {:tool (:name tool)}))
  (contracts/invoke-capability (:provider tool) (:capability tool) arguments ctx))
