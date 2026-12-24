(ns kimun.doc-generator.interface.doc-generator
  "Public interface of the `declare` component sub-namespace `generate`: delegating wrappers over `kimun.doc-generator.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.doc-generator.core :as impl]))

(defn forbidden "Delegates to `kimun.doc-generator.core/forbidden`; see the component interface." [& args] (apply impl/forbidden args))

(defn preview "Delegates to `kimun.doc-generator.core/preview`; see the component interface." [& args] (apply impl/preview args))

(defn reversibility "Delegates to `kimun.doc-generator.core/reversibility`; see the component interface." [& args] (apply impl/reversibility args))

(defn run "Delegates to `kimun.doc-generator.core/run`; see the component interface." [& args] (apply impl/run args))

(defn select-recipes "Delegates to `kimun.doc-generator.core/select-recipes`; see the component interface." [& args] (apply impl/select-recipes args))

(defn writeback-plan "Delegates to `kimun.doc-generator.core/writeback-plan`; see the component interface." [& args] (apply impl/writeback-plan args))
