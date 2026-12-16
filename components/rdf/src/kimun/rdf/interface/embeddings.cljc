(ns kimun.rdf.interface.embeddings
  "Public interface of the `rdf` component sub-namespace `embeddings`: delegating
   wrappers over `kimun.rdf.embeddings` for the vars used outside the component."
  (:require [kimun.rdf.embeddings :as impl]))

(defn active? "Delegates to `kimun.rdf.embeddings/active?`; see the component interface." [& args] (apply impl/active? args))

(defn embedder "Delegates to `kimun.rdf.embeddings/embedder`; see the component interface." [& args] (apply impl/embedder args))

(defn python-path "Delegates to `kimun.rdf.embeddings/python-path`; see the component interface." [& args] (apply impl/python-path args))
