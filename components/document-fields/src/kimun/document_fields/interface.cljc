(ns kimun.document-fields.interface
  "Public interface of the `runtime` component sub-namespace `models`: delegating wrappers over `kimun.document-fields.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.document-fields.core :as impl]))

(defn assign-files "Delegates to `kimun.document-fields.core/assign-files`; see the component interface." [& args] (apply impl/assign-files args))

(defn descriptor "Delegates to `kimun.document-fields.core/descriptor`; see the component interface." [& args] (apply impl/descriptor args))

(defn digest "Delegates to `kimun.document-fields.core/digest`; see the component interface." [& args] (apply impl/digest args))

(defn extract "Delegates to `kimun.document-fields.core/extract`; see the component interface." [& args] (apply impl/extract args))

(defn extract-raw "Delegates to `kimun.document-fields.core/extract-raw`; see the component interface." [& args] (apply impl/extract-raw args))

(defn headings "Delegates to `kimun.document-fields.core/headings`; see the component interface." [& args] (apply impl/headings args))

(defn linked-projection "Delegates to `kimun.document-fields.core/linked-projection`; see the component interface." [& args] (apply impl/linked-projection args))

(defn normalize-path "Delegates to `kimun.document-fields.core/normalize-path`; see the component interface." [& args] (apply impl/normalize-path args))

(defn raw-fields "Delegates to `kimun.document-fields.core/raw-fields`; see the component interface." [& args] (apply impl/raw-fields args))

(defn render "Delegates to `kimun.document-fields.core/render`; see the component interface." [& args] (apply impl/render args))

(defn rev-fields "Delegates to `kimun.document-fields.core/rev-fields`; see the component interface." [& args] (apply impl/rev-fields args))

(defn session-db "Delegates to `kimun.document-fields.core/session-db`; see the component interface." [& args] (apply impl/session-db args))

(defn validate "Delegates to `kimun.document-fields.core/validate`; see the component interface." [& args] (apply impl/validate args))

(defn validate-descriptor! "Delegates to `kimun.document-fields.core/validate-descriptor!`; see the component interface." [& args] (apply impl/validate-descriptor! args))
