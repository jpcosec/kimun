(ns kimun.sparql.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.sparql.core :as impl]))

(defn query
  "Delegates to `kimun.sparql.core/query`; see the component interface."
  [& args]
  (apply impl/query args))
