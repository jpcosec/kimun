(ns kimun.specir-rdf.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.specir-rdf.core :as impl]))

(def kind-iris
  "`kimun.specir-rdf.core/kind-iris`; see the component interface."
  impl/kind-iris)

(def relation-iris
  "`kimun.specir-rdf.core/relation-iris`; see the component interface."
  impl/relation-iris)

(def specir-shapes-turtle
  "`kimun.specir-rdf.core/specir-shapes-turtle`; see the component interface."
  impl/specir-shapes-turtle)

(defn uncovered-primitives
  "Delegates to `kimun.specir-rdf.core/uncovered-primitives`; see the component interface."
  [& args]
  (apply impl/uncovered-primitives args))

(defn project-specir
  "Delegates to `kimun.specir-rdf.core/project-specir`; see the component interface."
  [& args]
  (apply impl/project-specir args))

(defn validate-specir-rdf
  "Delegates to `kimun.specir-rdf.core/validate-specir-rdf`; see the component interface."
  [& args]
  (apply impl/validate-specir-rdf args))
