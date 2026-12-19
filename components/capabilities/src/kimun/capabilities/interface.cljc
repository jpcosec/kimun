(ns kimun.capabilities.interface
  "Public interface of the `capabilities` component (`T7`, `D5`, `D8`): unified
   `CapabilityProvider` composition, MCP `tools/list` JSON Schema derivation,
   read-only Code Mode catalog projection, and write guards."
  (:require [kimun.pkg.interface.capabilities :as caps]))

(defn normalize-capability "Delegates to `kimun.pkg.interface.capabilities/normalize-capability`." [& args] (apply caps/normalize-capability args))
(defn make-catalog-provider "Delegates to `kimun.pkg.interface.capabilities/make-catalog-provider`." [& args] (apply caps/make-catalog-provider args))
(defn merge-providers "Delegates to `kimun.pkg.interface.capabilities/merge-providers`." [& args] (apply caps/merge-providers args))
(defn provider->mcp-tools "Delegates to `kimun.pkg.interface.capabilities/provider->mcp-tools`." [& args] (apply caps/provider->mcp-tools args))
(defn provider->code-mode-entries "Delegates to `kimun.pkg.interface.capabilities/provider->code-mode-entries`." [& args] (apply caps/provider->code-mode-entries args))
(defn invoke-provider-tool "Delegates to `kimun.pkg.interface.capabilities/invoke-provider-tool`." [& args] (apply caps/invoke-provider-tool args))
