(ns kimun.typed-document.interface
  "Public interface of the `typed-document` component: delegating wrappers over `kimun.typed-document.core`; callers require only this namespace."
  (:require [kimun.typed-document.core :as impl]))

(defn assign-projection-files "Delegates to `kimun.typed-document.core/assign-projection-files`; see the component interface." [& args] (apply impl/assign-projection-files args))

(defn find-projection-for-path "Delegates to `kimun.typed-document.core/find-projection-for-path`; see the component interface." [& args] (apply impl/find-projection-for-path args))

(defn ingest-project "Delegates to `kimun.typed-document.core/ingest-project`; see the component interface." [& args] (apply impl/ingest-project args))

(defn linked-files "Delegates to `kimun.typed-document.core/linked-files`; see the component interface." [& args] (apply impl/linked-files args))

(defn projection-descriptor "Delegates to `kimun.typed-document.core/projection-descriptor`; see the component interface." [& args] (apply impl/projection-descriptor args))

(defn projection-rules "Delegates to `kimun.typed-document.core/projection-rules`; see the component interface." [& args] (apply impl/projection-rules args))

(defn render "Delegates to `kimun.typed-document.core/render`; see the component interface." [& args] (apply impl/render args))

(defn ring3-descriptor "Delegates to `kimun.typed-document.core/ring3-descriptor`; see the component interface." [& args] (apply impl/ring3-descriptor args))

(defn validate-projections! "Delegates to `kimun.typed-document.core/validate-projections!`; see the component interface." [& args] (apply impl/validate-projections! args))

(defn project-document "Delegates to `kimun.typed-document.core/project-document`; see the component interface." [& args] (apply impl/project-document args))

(defn read-tokens "Delegates to `kimun.typed-document.core/read-tokens`; see the component interface." [& args] (apply impl/read-tokens args))

(defn field-values "Delegates to `kimun.typed-document.core/field-values`; see the component interface." [& args] (apply impl/field-values args))

(defn patch-document "Delegates to `kimun.typed-document.core/patch-document`; see the component interface." [& args] (apply impl/patch-document args))
