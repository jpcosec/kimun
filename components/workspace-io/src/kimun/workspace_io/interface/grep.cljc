(ns kimun.workspace-io.interface.grep
  "Public interface of `workspace-io` sub-namespace `grep`: delegating wrappers
   over `kimun.workspace-io.grep`."
  (:require [kimun.workspace-io.grep :as impl]))

(defn grep-project "Delegates to `kimun.workspace-io.grep/grep-project`." [& args] (apply impl/grep-project args))
(defn project-root-for "Delegates to `kimun.workspace-io.grep/project-root-for`." [& args] (apply impl/project-root-for args))
(defn search-docs "Delegates to `kimun.workspace-io.grep/search-docs`." [& args] (apply impl/search-docs args))
