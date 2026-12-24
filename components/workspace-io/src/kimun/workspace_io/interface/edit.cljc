(ns kimun.workspace-io.interface.edit
  "Public interface of `workspace-io` sub-namespace `edit`: delegating wrappers
   over `kimun.workspace-io.edit`."
  (:require [kimun.workspace-io.edit :as impl]))

(defn apply-edits "Delegates to `kimun.workspace-io.edit/apply-edits`." [& args] (apply impl/apply-edits args))
