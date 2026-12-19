(ns kimun.pkg.interface.bridge
  "Public interface of the `pkg` component sub-namespace `bridge`: delegating
   wrappers over `kimun.pkg.bridge` for declarative ontology bridges (`T6`)."
  (:require [kimun.pkg.bridge :as impl]))

(defn make-bridge "Delegates to `kimun.pkg.bridge/make-bridge`." [& args] (apply impl/make-bridge args))
(defn validate-bridge "Delegates to `kimun.pkg.bridge/validate-bridge`." [& args] (apply impl/validate-bridge args))
(defn apply-bridge "Delegates to `kimun.pkg.bridge/apply-bridge`." [& args] (apply impl/apply-bridge args))
(defn bridge->ring3-descriptor "Delegates to `kimun.pkg.bridge/bridge->ring3-descriptor`." [& args] (apply impl/bridge->ring3-descriptor args))
