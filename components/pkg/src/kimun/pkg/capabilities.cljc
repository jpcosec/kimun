(ns kimun.pkg.capabilities
  "Unified `CapabilityProvider` helpers (`T7`, `D5`, `D8`): normalizes
   capability descriptors, composes multiple providers, projects JSON Schemas
   for MCP `tools/list` and read-only Code Mode catalogs, and enforces read-only
   write guards."
  (:require [clojure.string :as str]
            [kimun.base.interface.err :as err]
            [kimun.base.interface.schema :as schema]
            [kimun.ports.interface.contracts :as contracts]))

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

(defn make-catalog-provider
  "Builds a `CapabilityProvider` over `cap-entries` and an optional map
   `handlers` (`{cap-name (fn [args ctx] ...)}`)."
  [cap-entries handlers]
  (let [norm (mapv normalize-capability cap-entries)]
    (reify contracts/CapabilityProvider
      (provider-capabilities [_] norm)
      (invoke-capability [_ cap-name args ctx]
        (if-let [f (get handlers cap-name)]
          (f args ctx)
          (err/raise :catalog/no-handler
                     (str "no handler bound for capability " (pr-str cap-name))
                     {:capability cap-name}))))))

(defn merge-providers
  "Composes multiple `CapabilityProvider` instances into one unified provider."
  [providers]
  (let [ps (vec (remove nil? providers))
        caps (vec (for [p ps
                        c (contracts/provider-capabilities p)]
                    (normalize-capability c)))
        owner (into {} (for [p ps
                             c (contracts/provider-capabilities p)]
                         [(:name c) p]))]
    (reify contracts/CapabilityProvider
      (provider-capabilities [_] caps)
      (invoke-capability [_ cap-name args ctx]
        (if-let [p (get owner cap-name)]
          (contracts/invoke-capability p cap-name args ctx)
          (err/raise :catalog/unknown-capability
                     (str "unknown capability " (pr-str cap-name))
                     {:capability cap-name}))))))

(defn provider->mcp-tools
  "Projects every capability of `provider` into MCP `tools/list` tool maps,
   deriving JSON Schemas via `kimun.base.interface.schema/schema->json-schema`."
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

(defn provider->code-mode-entries
  "Projects read-only capabilities of `provider` into Code Mode catalog entries
   (write capabilities are excluded per D5)."
  [provider]
  (->> (contracts/provider-capabilities provider)
       (map normalize-capability)
       (filter :read-only?)
       (mapv (fn [c]
               {:name (str "sdk/" (:name c))
                :signature (or (:signature c) (str "(sdk/" (:name c) " args)"))
                :doc (:doc c)
                :example (or (:example c) (str "(sdk/" (:name c) " {})"))}))))

(defn invoke-provider-tool
  "Invokes a `CapabilityProvider`-backed MCP tool map, enforcing `D5` read-only
   mode when `(:read-only? ctx)` is true."
  [tool arguments ctx]
  (when (and (:read-only? ctx) (not (:read-only tool)))
    (err/raise :mcp/read-only
               (str "tool `" (:name tool) "` writes and is blocked in read-only mode")
               {:tool (:name tool)}))
  (contracts/invoke-capability (:provider tool) (:capability tool) arguments ctx))
