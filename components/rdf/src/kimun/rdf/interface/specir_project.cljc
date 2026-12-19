(ns kimun.rdf.interface.specir-project
  "Public interface of the `rdf` component sub-namespace `specir-project`:
   delegating wrappers over `kimun.rdf.specir-project`."
  (:require [kimun.rdf.specir-project :as impl]))

(def kind-iris "Delegates to `kimun.rdf.specir-project/kind-iris`." impl/kind-iris)
(def relation-iris "Delegates to `kimun.rdf.specir-project/relation-iris`." impl/relation-iris)
(def specir-shapes-turtle "Delegates to `kimun.rdf.specir-project/specir-shapes-turtle`." impl/specir-shapes-turtle)
(defn uncovered-primitives "Delegates to `kimun.rdf.specir-project/uncovered-primitives`." [& args] (apply impl/uncovered-primitives args))
(defn project-specir "Delegates to `kimun.rdf.specir-project/project-specir`." [& args] (apply impl/project-specir args))
(defn validate-specir-rdf "Delegates to `kimun.rdf.specir-project/validate-specir-rdf`." [& args] (apply impl/validate-specir-rdf args))
