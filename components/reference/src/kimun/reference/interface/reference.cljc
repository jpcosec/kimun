(ns kimun.reference.interface.reference
  "Says what a reference names in a project."
  (:require [kimun.reference.core :as core]))

(defn resolve-reference
  "Resolves a reference against a db: kind, origin, existence, types and the views that open it."
  [& args]
  (apply core/resolve-reference args))
