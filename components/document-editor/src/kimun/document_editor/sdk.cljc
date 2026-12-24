(ns kimun.document-editor.sdk
  "The block recomposition of the SDK: `recompose-doc`."
  (:require [kimun.document-editor.interface.document-editor :as authoring]))

(def ^:private catalog
  [{:name "recompose-doc"
    :signature "(recompose-doc kind blocks)"
    :category "authoring"
    :read-only true
    :doc "Recompose edited block maps back into canonical file text."
    :example "(recompose-doc \"markdown\" [{:content \"# Hola\"} {:content \"Texto.\"}])"}])

(defn- fns
  "The functions of the `blocks` group over the session context."
  [_]
  {'recompose-doc
   (fn [kind blocks]
     (authoring/recompose-document kind blocks))})

(def group
  "The `blocks` functions of the SDK: `{:name :catalog :fns}`."
  {:name "blocks"
   :catalog catalog
   :fns fns})
