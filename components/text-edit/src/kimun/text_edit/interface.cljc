(ns kimun.text-edit.interface
  "Applies text edits to a snapshot of a file."
  (:require [kimun.text-edit.edit :as impl]))

(defn apply-edits "Delegates to `kimun.text-edit.edit/apply-edits`." [& args] (apply impl/apply-edits args))
