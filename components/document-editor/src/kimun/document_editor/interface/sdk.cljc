(ns kimun.document-editor.interface.sdk
  "The group of SDK functions this component offers to a project session."
  (:require [kimun.document-editor.sdk :as impl]))

(def group
  "`{:name :catalog :fns}` of this component, to be composed by `kimun.sdk.interface/compose`."
  impl/group)
