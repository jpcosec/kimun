(ns kimun.document-model.interface
  "Public interface of the `document-model` component: delegating wrappers over `kimun.document-model.core`; callers require only this namespace."
  (:require [kimun.document-model.core :as impl]))

(defn validate! "Delegates to `kimun.document-model.core/validate!`; see the component interface." [& args] (apply impl/validate! args))

(defn index-models "Delegates to `kimun.document-model.core/index-models`; see the component interface." [& args] (apply impl/index-models args))

(defn hierarchy "Delegates to `kimun.document-model.core/hierarchy`; see the component interface." [& args] (apply impl/hierarchy args))

(defn isa-model? "Delegates to `kimun.document-model.core/isa-model?`; see the component interface." [& args] (apply impl/isa-model? args))

(defn ancestors-of "Delegates to `kimun.document-model.core/ancestors-of`; see the component interface." [& args] (apply impl/ancestors-of args))

(defn compose-selector "Delegates to `kimun.document-model.core/compose-selector`; see the component interface." [& args] (apply impl/compose-selector args))

(defn compose-projections "Delegates to `kimun.document-model.core/compose-projections`; see the component interface." [& args] (apply impl/compose-projections args))
