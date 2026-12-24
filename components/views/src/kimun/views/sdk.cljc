(ns kimun.views.sdk
  "The SDK help of the views a project declares; the session itself answers `(views)`.")

(def ^:private catalog
  [{:name "views"
    :signature "(views)"
    :category "views"
    :read-only true
    :doc "List the views declared with (def-view name \"doc\" spec) in kimun/*.clj: [{:name :doc :spec :context :at}]."
    :example "(views)"}])

(defn- fns
  "No functions of its own: `views` is a form of the session."
  [_]
  {})

(def group
  "The `views` functions of the SDK: `{:name :catalog :fns}`."
  {:name "views"
   :catalog catalog
   :fns fns})
