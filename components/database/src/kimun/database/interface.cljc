(ns kimun.database.interface
  "The graph database: Datomic Local, one per project and branch."
  (:require [kimun.database.core :as impl]))

(def long-mark
  "How every `stand-in` starts."
  impl/long-mark)

(def schema-version
  "The version of the schema of the graph this kimun writes; a database of another one is set aside when opened."
  impl/schema-version)

(defn stand-in
  "`v`, or for a string the database cannot hold, a short one only that string has."
  [v]
  (impl/stand-in v))

(defn exists?
  "True when the store of `config` (as `open` takes it) is on disk; loads no Datomic."
  [config]
  (impl/exists? config))

(defn open
  "Opens the database of `{:storage-dir dir-or-:mem :project p :branch b :schema s}`, `:schema` replacing that of the graph; raises `:database/locked` when another process holds it."
  [config]
  (impl/open config))

(defn close!
  "Closes `conn`."
  [conn]
  (impl/close! conn))

(defn set-aside!
  "Closes `conn` and moves its database to `<dir>.unreadable-<ms>`, saying `why` on stderr."
  [conn why]
  (impl/set-aside! conn why))

(defn transact!
  "Writes `tx` in one transaction: for a database of its own `:schema`."
  [conn tx]
  (impl/transact! conn tx))

(defn publish!
  "One publication on `conn`, in one transaction that moves the head from `:basis` to itself: `{:basis t :batch b :whole? w :head commit :files-root r :rules r :ops [op]}`; returns `{:t t :batch b}`. Raises `:database/conflict` over another head and `:database/needs-whole` when it has to be sent with `:whole?` and everything in `:ops`."
  [conn publication]
  (impl/publish! conn publication))

(defn db
  "The database value now, or as it was at publication `t`."
  ([conn] (impl/db conn))
  ([conn t] (impl/db conn t)))

(defn q
  "Runs Datalog `query` over `db` and `inputs`."
  [query db & inputs]
  (apply impl/q query db inputs))

(defn entities
  "`{eid {attr value}}` of the datoms of `attrs` in `db`; a ref is an eid."
  [db attrs]
  (impl/entities db attrs))

(defn head
  "`{:t t :batch b}` of the last publication of `conn` written to its end, or nil; `(db conn t)` is the database as published."
  [conn]
  (impl/head conn))

(defn publications
  "The publications of `conn` written to their end, oldest first: `{:n :t :batch :at :head :files-root :rules}`; `(db conn t)` is the database as each left it. They start when this database was made."
  [conn]
  (impl/publications conn))

(defn touched
  "The `:prop/id` of every proposition of which something was written after publication `from` and up to `to` (both `:t`), itself, where it is said or the files it was read from; those no longer there too."
  [conn from to]
  (impl/touched conn from to))
