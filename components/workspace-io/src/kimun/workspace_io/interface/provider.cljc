(ns kimun.workspace-io.interface.provider
  "Public interface of `workspace-io` sub-namespace `provider`: delegating wrapper
   over `kimun.workspace-io.provider/make-workspace-io`."
  (:require [kimun.workspace-io.provider :as impl]))

(defn make-workspace-io "Delegates to `kimun.workspace-io.provider/make-workspace-io`." [& args] (apply impl/make-workspace-io args))
(defn git-merge3 "Delegates to `kimun.workspace-io.provider/git-merge3`." [& args] (apply impl/git-merge3 args))
