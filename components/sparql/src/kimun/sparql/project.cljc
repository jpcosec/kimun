(ns kimun.sparql.project
  "A SPARQL query over a project: opens a read-only session of it."
  (:require [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.sparql.core :as core]))

(defn query-project
  "The result of SPARQL `query` (`opts` `:contexts`, `:limit`) over the project at `cwd`, in a
   session opened with `session-opts`."
  [cwd session-opts query opts]
  (project-session/with-project-session cwd session-opts
    (fn [{s :session}]
      (core/query (:db (session/snapshot s)) query opts))))
