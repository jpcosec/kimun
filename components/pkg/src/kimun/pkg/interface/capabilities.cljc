(ns kimun.pkg.interface.capabilities
  "Public interface of `pkg` sub-namespace `capabilities`: delegating wrappers
   over `kimun.pkg.capabilities` (`T7`)."
  (:require [kimun.pkg.capabilities :as impl]))

(defn normalize-capability "Delegates to `kimun.pkg.capabilities/normalize-capability`." [& args] (apply impl/normalize-capability args))
(defn make-catalog-provider "Delegates to `kimun.pkg.capabilities/make-catalog-provider`." [& args] (apply impl/make-catalog-provider args))
(defn merge-providers "Delegates to `kimun.pkg.capabilities/merge-providers`." [& args] (apply impl/merge-providers args))
(defn provider->mcp-tools "Delegates to `kimun.pkg.capabilities/provider->mcp-tools`." [& args] (apply impl/provider->mcp-tools args))
(defn provider->code-mode-entries "Delegates to `kimun.pkg.capabilities/provider->code-mode-entries`." [& args] (apply impl/provider->code-mode-entries args))
(defn invoke-provider-tool "Delegates to `kimun.pkg.capabilities/invoke-provider-tool`." [& args] (apply impl/invoke-provider-tool args))
