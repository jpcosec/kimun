(ns kimun.session.interface.sdk
  "The group of SDK functions this component offers to a project session."
  (:require [kimun.session.sdk :as impl]))

(def group
  "`{:name :catalog :fns}` of this component, to be composed by `kimun.sdk.interface/compose`."
  impl/group)

(def help-entries
  "Catalog of the forms a live session evaluates: `{:form :doc}`."
  impl/help-entries)
