(ns kimun.workspace-io.interface.edit
  "Public interface of `workspace-io` sub-namespace `edit`: delegating wrappers
   over `kimun.workspace-io.edit`."
  (:require [kimun.workspace-io.edit :as impl]))

(defn normalize-edits "Delegates to `kimun.workspace-io.edit/normalize-edits`." [& args] (apply impl/normalize-edits args))
(defn find-spans "Delegates to `kimun.workspace-io.edit/find-spans`." [& args] (apply impl/find-spans args))
(defn span-too-large? "Delegates to `kimun.workspace-io.edit/span-too-large?`." [& args] (apply impl/span-too-large? args))
(defn apply-edits "Delegates to `kimun.workspace-io.edit/apply-edits`." [& args] (apply impl/apply-edits args))
