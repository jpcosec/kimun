(ns kimun.graph-store.interface
  "The stored graph of a project: opened per database, written by a thread of its
   own, read as what it will hold once written."
  (:require [kimun.graph-store.core :as impl]))

(defn open-store
  "The store of `{:dir :project :branch}` (`dir` a path or `:mem`), one per database
   in the process; release it with `release-store!`. Raises `:database/locked`."
  [config]
  (impl/open-store config))

(defn release-store!
  "Lets go of `store`; the last one waits for what is left to write and closes."
  [store]
  (impl/release-store! store))

(defn enqueue!
  "Leaves the publication of `db` with `delta` to the writer and returns; without
   `db` it builds on what was taken before."
  [store db delta]
  (impl/enqueue! store db delta))

(defn latest-db
  "The kernel `db` the database will hold, or nil when nothing was written."
  [store]
  (impl/latest-db store))

(defn latest-watermark
  "The watermark of `latest-db`, with its `:files`, or nil."
  [store]
  (impl/latest-watermark store))

(defn activities
  "The `prov:Activity` records of `latest-db`, sorted by `:at`."
  [store]
  (impl/activities store))

(defn stored-db
  "The kernel `db` read from the database, once everything given is written."
  [store]
  (impl/stored-db store))

(defn store-error
  "Why the last publication of `store` failed, or nil."
  [store]
  (impl/store-error store))

(defn publish-error
  "Why the last publication of `branch` under `dir` failed, or nil."
  [dir branch]
  (impl/publish-error dir branch))

(defn keep-stores-open!
  "Releasing no longer closes a database, so no command of a long-lived process
   waits for a publication; `close-stores!` ends it."
  []
  (impl/keep-stores-open!))

(defn close-stores!
  "Closes the databases nobody holds, once what is left is written."
  []
  (impl/close-stores!))
