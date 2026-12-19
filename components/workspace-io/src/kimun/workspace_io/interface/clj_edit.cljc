(ns kimun.workspace-io.interface.clj-edit
  "Public interface of `workspace-io` sub-namespace `clj-edit`: delegating
   wrappers over `kimun.workspace-io.clj-edit`."
  (:require [kimun.workspace-io.clj-edit :as impl]))

(defn append-top-level-form "Delegates to `kimun.workspace-io.clj-edit/append-top-level-form`." [& args] (apply impl/append-top-level-form args))
(defn remove-top-level-form "Delegates to `kimun.workspace-io.clj-edit/remove-top-level-form`." [& args] (apply impl/remove-top-level-form args))
(defn replace-top-level-form "Delegates to `kimun.workspace-io.clj-edit/replace-top-level-form`." [& args] (apply impl/replace-top-level-form args))
