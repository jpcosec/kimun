(ns kimun.embeddings.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.embeddings.core :as impl]))

(defn scorer
  "Delegates to `kimun.embeddings.core/scorer`; see the component interface."
  [& args]
  (apply impl/scorer args))

(defn python-path
  "Delegates to `kimun.embeddings.core/python-path`; see the component interface."
  [& args]
  (apply impl/python-path args))
