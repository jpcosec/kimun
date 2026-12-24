(ns kimun.sdk.interface
  "Composes the groups of functions a project session offers. Knows no group: each one
   lives with the component that owns its operations."
  (:require [kimun.sdk.core :as impl]))

(defn catalog "Delegates to `kimun.sdk.core/catalog`; see the component interface." [& args] (apply impl/catalog args))

(defn compose "Delegates to `kimun.sdk.core/compose`; see the component interface." [& args] (apply impl/compose args))
