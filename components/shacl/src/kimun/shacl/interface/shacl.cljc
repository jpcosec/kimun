(ns kimun.shacl.interface.shacl
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.shacl.core :as impl]))

(defn shapes-graph
  "Delegates to `kimun.shacl.core/shapes-graph`; see the component interface."
  [& args]
  (apply impl/shapes-graph args))

(defn validate-shapes
  "Delegates to `kimun.shacl.core/validate-shapes`; see the component interface."
  [& args]
  (apply impl/validate-shapes args))
