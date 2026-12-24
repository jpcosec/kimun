(ns kimun.reasoner.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.reasoner.core :as impl]))

(def grammar-prefixes
  "`kimun.reasoner.core/grammar-prefixes`; see the component interface."
  impl/grammar-prefixes)

(defn reason-ops
  "Delegates to `kimun.reasoner.core/reason-ops`; see the component interface."
  [& args]
  (apply impl/reason-ops args))
