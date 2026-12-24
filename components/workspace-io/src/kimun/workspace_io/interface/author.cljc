(ns kimun.workspace-io.interface.author
  "Public interface of `workspace-io` sub-namespace `author`: delegating wrappers
   over `kimun.workspace-io.author`."
  (:require [kimun.workspace-io.author :as impl]))

(defn now-iso "Delegates to `kimun.workspace-io.author/now-iso`." [& args] (apply impl/now-iso args))
(defn resolve-author "Delegates to `kimun.workspace-io.author/resolve-author`." [& args] (apply impl/resolve-author args))

(defn sdk-author "Delegates to `kimun.workspace-io.author/sdk-author`." [& args] (apply impl/sdk-author args))
