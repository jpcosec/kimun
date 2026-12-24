(ns kimun.semantic-engine.interface.sdk
  "The group of SDK functions this component offers to a project session."
  (:require [kimun.semantic-engine.sdk :as impl]))

(def group
  "`{:name :catalog :fns}` of this component, to be composed by `kimun.sdk.interface/compose`."
  impl/group)
