(ns kimun.workspace-io.interface.files
  "Public interface of `workspace-io` sub-namespace `files`: delegating wrappers
   over `kimun.workspace-io.files`."
  (:require [kimun.workspace-io.files :as impl]))

(defn kimun-files "Delegates to `kimun.workspace-io.files/kimun-files`." [& args] (apply impl/kimun-files args))
(defn locked-sources "Delegates to `kimun.workspace-io.files/locked-sources`." [& args] (apply impl/locked-sources args))
(defn project-sources "Delegates to `kimun.workspace-io.files/project-sources`." [& args] (apply impl/project-sources args))
(defn project-reader "Delegates to `kimun.workspace-io.files/project-reader`." [& args] (apply impl/project-reader args))
(defn repo-file-list "Delegates to `kimun.workspace-io.files/repo-file-list`." [& args] (apply impl/repo-file-list args))
