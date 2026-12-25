(ns kimun.database.interface
  "The graph database: Datomic Local, one per project and branch."
  (:require [kimun.database.core :as impl]))

(defn exists?
  "True when the store of `config` (as `open` takes it) is on disk; loads no Datomic."
  [config]
  (impl/exists? config))

(defn open
  "Opens the database of `{:storage-dir dir-or-:mem :project p :branch b}`; raises `:database/locked` when another process holds it."
  [config]
  (impl/open config))

(defn close!
  "Closes `conn`."
  [conn]
  (impl/close! conn))

(defn publish!
  "One publication on `conn`: `{:basis t :head commit :files-root r :rules r :retract-files [f] :ops [op]}`; returns `{:t t}`."
  [conn publication]
  (impl/publish! conn publication))

(defn db
  "The database value now, or as it was at publication `t`."
  ([conn] (impl/db conn))
  ([conn t] (impl/db conn t)))

(defn with-ops
  "The current value with `ops` applied, writing nothing."
  [db ops]
  (impl/with-ops db ops))

(defn q
  "Runs Datalog `query` over `db` and `inputs`."
  [query db & inputs]
  (apply impl/q query db inputs))

(defn pull
  "Pulls `pattern` for `eid`."
  [db pattern eid]
  (impl/pull db pattern eid))

(defn entities
  "`{eid {attr value}}` of the datoms of `attrs` in `db`; a ref is an eid."
  [db attrs]
  (impl/entities db attrs))

(defn complete?
  "True when `db` holds a publication written to its end."
  [db]
  (impl/complete? db))
