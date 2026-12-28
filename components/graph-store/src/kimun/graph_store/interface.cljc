(ns kimun.graph-store.interface
  "The stored graph of a project: opened per database, written by a thread of its
   own, read as what it will hold once written."
  (:require [kimun.graph-store.core :as impl]
            [kimun.graph-store.publications :as publications]))

(def schema-version
  "The version of the schema of the databases this kimun writes (`kimun.database.interface/schema-version`)."
  impl/schema-version)

(defn open-store
  "The store of `{:dir :project :branch}` (`dir` a path or `:mem`), one per database
   in the process; release it with `release-store!`. Raises `:database/locked`."
  [config]
  (impl/open-store config))

(defn stored?
  "True when the database of `config` (as `open-store` takes it) is on disk already;
   opens and makes nothing."
  [config]
  (impl/stored? config))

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

(defn publications
  "The publications of the database of `store`, oldest first: `{:n :at :commit
   :batch}`, number in order, ISO instant, the commit git was at and the batch. They
   start when the database was made."
  [store]
  (impl/publications store))

(defn said-at
  "What the project said at the publication `name` means (its number, its batch or
   the start of its commit): `{:publication p :statements [{:statement :context
   :sources :declared-at :id}] :contexts {context n}}`. `opts` `{:context c :about
   name}` choose the statements; with neither, those read from project files.
   Raises `:publication/unknown` and `:publication/ambiguous`."
  [store name opts]
  (impl/said-at store name opts))

(defn changes-between
  "What changed between the publications `from` and `to` mean: `{:from p :to p
   :files-changed [path] :declarations-changed b :appeared [statement]
   :disappeared [statement] :changed [statement with :sources-gained :sources-lost
   :declared-at-gained :declared-at-lost]}`; `opts` as in `said-at`, with neither
   every change."
  [store from to opts]
  (impl/changes-between store from to opts))

(defn propositions-at
  "The propositions the database held at the publication `name` means (as `said-at`
   names it), as the kernel keeps them: `{:publication p :propositions [..]}`."
  [store name]
  (impl/propositions-at store name))

(defn ids-starting
  "The ids of the propositions some publication wrote something of that start with
   `prefix`, sorted; the ones no longer said are among them."
  [store prefix]
  (impl/ids-starting store prefix))

(defn told-statements
  "The kernel `propositions` as they are told, in their order: `{:statement :context
   :sources :declared-at :id}` each, one that names another of them written out. Pure."
  [propositions]
  (publications/told-statements propositions))

(defn statement-history
  "Since when the project says each proposition of `ids`: `{id {:id :statement
   :context :said-now :said-since :history [{:publication p :said b :sources
   [path]}]}}`, plus `:last-said` and `:stopped-at` when the last publication does
   not say it; an id no publication said is absent. `:said-since` is the publication
   that began the last run of publications saying it, and `:history` has one entry
   per publication where it began, stopped or changed the files it is read from."
  [store ids]
  (impl/statement-history store ids))
