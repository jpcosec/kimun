(ns kimun.document-fields.interface
  "Public interface of the `document-fields` component: the fields of a project's documents and
   the declared models that read them."
  (:require [kimun.document-fields.core :as impl]
            [kimun.document-fields.direct :as direct]
            [kimun.document-fields.linked :as linked]
            [kimun.document-fields.models :as models]
            [kimun.document-fields.overview :as overview]))

(defn descriptor "Delegates to `kimun.document-fields.core/descriptor`; see the component interface." [& args] (apply impl/descriptor args))

(defn extract "Delegates to `kimun.document-fields.core/extract`; see the component interface." [& args] (apply impl/extract args))

(defn normalize-path "Delegates to `kimun.document-fields.core/normalize-path`; see the component interface." [& args] (apply impl/normalize-path args))

(defn raw-fields "Delegates to `kimun.document-fields.core/raw-fields`; see the component interface." [& args] (apply impl/raw-fields args))

(defn render "Delegates to `kimun.document-fields.core/render`; see the component interface." [& args] (apply impl/render args))

(defn session-db "Delegates to `kimun.document-fields.core/session-db`; see the component interface." [& args] (apply impl/session-db args))

(defn validate "Delegates to `kimun.document-fields.core/validate`; see the component interface." [& args] (apply impl/validate args))

(defn existing-file "Delegates to `kimun.document-fields.direct/existing-file`; see the component interface." [& args] (apply direct/existing-file args))

(defn read-payload "Delegates to `kimun.document-fields.direct/read-payload`; see the component interface." [& args] (apply direct/read-payload args))

(defn extract-strict "Delegates to `kimun.document-fields.direct/extract-strict`; see the component interface." [& args] (apply direct/extract-strict args))

(defn resolve-model "Delegates to `kimun.document-fields.direct/resolve-model`; see the component interface." [& args] (apply direct/resolve-model args))

(defn read-field "Delegates to `kimun.document-fields.linked/read-field`; see the component interface." [& args] (apply linked/read-field args))

(defn write-field! "Delegates to `kimun.document-fields.linked/write-field!`; see the component interface." [& args] (apply linked/write-field! args))

(defn model-summaries "Delegates to `kimun.document-fields.models/model-summaries`; see the component interface." [& args] (apply models/model-summaries args))

(defn model-rules "Delegates to `kimun.document-fields.models/model-rules`; see the component interface." [& args] (apply models/model-rules args))

(defn add-field! "Delegates to `kimun.document-fields.models/add-field!`; see the component interface." [& args] (apply models/add-field! args))

(defn remove-field! "Delegates to `kimun.document-fields.models/remove-field!`; see the component interface." [& args] (apply models/remove-field! args))

(defn check-models "Delegates to `kimun.document-fields.models/check-models`; see the component interface." [& args] (apply models/check-models args))

(defn declared-models "The declared models as data, and those that do not compile." [& args] (apply overview/declared-models args))

(defn model-template "The template of a model, by name." [& args] (apply overview/model-template args))

(defn documents "The documents the models read, with their fields and version." [& args] (apply overview/documents args))

(defn linked-document "A document with the projection that reads it and its text." [& args] (apply overview/linked-document args))

(defn outline "A document with its model, fields and headings." [& args] (apply overview/outline args))
