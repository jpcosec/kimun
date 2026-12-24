(ns kimun.document-editor.interface.document-editor
  "Public interface of the `declare` component sub-namespace `authoring`: delegating wrappers over `kimun.document-editor.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.document-editor.core :as impl]))

(defn declaration-files "Delegates to `kimun.document-editor.core/declaration-files`; see the component interface." [& args] (apply impl/declaration-files args))

(defn decompose-document "Delegates to `kimun.document-editor.core/decompose-document`; see the component interface." [& args] (apply impl/decompose-document args))

(defn extract-block "Delegates to `kimun.document-editor.core/extract-block`; see the component interface." [& args] (apply impl/extract-block args))

(defn move-block "Delegates to `kimun.document-editor.core/move-block`; see the component interface." [& args] (apply impl/move-block args))

(defn normalize-rel-path "Delegates to `kimun.document-editor.core/normalize-rel-path`; see the component interface." [& args] (apply impl/normalize-rel-path args))

(defn recompose-document "Delegates to `kimun.document-editor.core/recompose-document`; see the component interface." [& args] (apply impl/recompose-document args))

(defn safe-project-path "Delegates to `kimun.document-editor.core/safe-project-path`; see the component interface." [& args] (apply impl/safe-project-path args))

(defn save-document! "Delegates to `kimun.document-editor.core/save-document!`; see the component interface." [& args] (apply impl/save-document! args))

(defn save-documents! "Delegates to `kimun.document-editor.core/save-documents!`; see the component interface." [& args] (apply impl/save-documents! args))

(defn unwrap-block "Delegates to `kimun.document-editor.core/unwrap-block`; see the component interface." [& args] (apply impl/unwrap-block args))

(defn wrap-block "Delegates to `kimun.document-editor.core/wrap-block`; see the component interface." [& args] (apply impl/wrap-block args))

(defn classify-kind "Delegates to `kimun.document-editor.core/classify-kind`; see the component interface." [& args] (apply impl/classify-kind args))
