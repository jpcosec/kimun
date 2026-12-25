(ns kimun.specir-rdf.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.specir-rdf.core :as impl]))

(defn validate-specir-rdf
  "Delegates to `kimun.specir-rdf.core/validate-specir-rdf`; see the component interface."
  [& args]
  (apply impl/validate-specir-rdf args))
