(ns kimun.sparql.project
  "A SPARQL query over a project: opens a read-only session of it."
  (:require [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.sparql.core :as core]))

(defn query-project
  "The result of SPARQL `query` (`opts` `:contexts`, `:limit`) over the project at `cwd`: in
   the read session of the project, or in one of its own when `session-opts` asks for an
   `:engine` or `:no-reading`."
  [cwd session-opts query opts]
  ((if (or (:engine session-opts) (:no-reading session-opts))
     project-session/with-project-session
     project-session/with-read-session)
   cwd session-opts
   (fn [{s :session}]
     (core/query (:db (session/snapshot s)) query opts))))
