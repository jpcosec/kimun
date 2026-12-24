(ns kimun.embeddings.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.embeddings.core :as impl]))

(defn active?
  "Delegates to `kimun.embeddings.core/active?`; see the component interface."
  [& args]
  (apply impl/active? args))

(defn embedder
  "Delegates to `kimun.embeddings.core/embedder`; see the component interface."
  [& args]
  (apply impl/embedder args))

(defn python-path
  "Delegates to `kimun.embeddings.core/python-path`; see the component interface."
  [& args]
  (apply impl/python-path args))
