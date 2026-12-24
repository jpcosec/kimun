(ns kimun.rdf.interface.iri
  "Public interface of the `rdf` component sub-namespace `iri`: the IRI rules other components need."
  (:require [kimun.rdf.iri :as impl]))

(defn context-iris
  "Delegates to `kimun.rdf.iri/context-iris`; see the component interface."
  [& args]
  (apply impl/context-iris args))

(defn iri->ref
  "Delegates to `kimun.rdf.iri/iri->ref`; see the component interface."
  [& args]
  (apply impl/iri->ref args))

(defn node-iri
  "Delegates to `kimun.rdf.iri/node-iri`; see the component interface."
  [& args]
  (apply impl/node-iri args))

(defn vocab
  "Delegates to `kimun.rdf.iri/vocab`; see the component interface."
  [& args]
  (apply impl/vocab args))
