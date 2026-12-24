(ns kimun.project-writer.interface.edit-code
  "The SDK code that edits a project file."
  (:require [kimun.project-writer.edit-code :as impl]))

(defn edit-code "Delegates to `kimun.project-writer.edit-code/edit-code`; see the component interface." [& args] (apply impl/edit-code args))
