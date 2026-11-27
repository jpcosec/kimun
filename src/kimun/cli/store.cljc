(ns kimun.cli.store
  "Locating, opening and creating the `.kimun/` store of the CLI (docs/v2/06 §1):
   thin facade delegating all store discovery, opening, backend, and link
   operations to `kimun.surface.store-io`."
  (:require [kimun.surface.store-io :as store-io]))

(def dirname
  "Name of the store directory inside a project (`kimun.surface.store-io/dirname`)."
  store-io/dirname)

(defn descriptor-path
  "Path of `store.edn` inside store directory `dir` (`kimun.surface.store-io/descriptor-path`)."
  [dir]
  (store-io/descriptor-path dir))

(defn store?
  "Whether `dir` holds a `store.edn` (`kimun.surface.store-io/store?`)."
  [dir]
  (store-io/store? dir))

(defn discover
  "Walks up from `start-dir` looking for `.kimun/store.edn` (`kimun.surface.store-io/discover`)."
  [start-dir]
  (store-io/discover start-dir))

(defn normalize-store-path
  "Normalizes a user-supplied store path (`kimun.surface.store-io/normalize-store-path`)."
  [p]
  (store-io/normalize-store-path p))

(defn resolve-store
  "Store directory for `opts`, `env` and `cwd` (`kimun.surface.store-io/resolve-store`)."
  [opts env cwd]
  (store-io/resolve-store opts env cwd))

(defn backend
  "The files backend of store directory `dir` (`kimun.surface.store-io/backend`)."
  [dir]
  (store-io/backend dir))

(defn open!
  "Opens the store at `dir` (`kimun.surface.store-io/open!`)."
  [dir]
  (store-io/open! dir))

(defn open-for
  "`open!` of the store resolved from `opts` and `ctx` (`kimun.surface.store-io/open-for`)."
  [opts ctx]
  (store-io/open-for opts ctx))

(defn store-ref
  "`{:name :path}` naming a store (`kimun.surface.store-io/store-ref`)."
  ([opened] (store-io/store-ref opened))
  ([descriptor path] (store-io/store-ref descriptor path)))

(defn write-file!
  "Writes `text` at `root`/`path` (`kimun.surface.store-io/write-file!`)."
  [root path text]
  (store-io/write-file! root path text))

(defn default-name
  "Default store name for directory `dir` (`kimun.surface.store-io/default-name`)."
  [dir]
  (store-io/default-name dir))

(defn init!
  "Creates a store at `dir` (`kimun.surface.store-io/init!`)."
  [dir opts]
  (store-io/init! dir opts))

(defn link!
  "Links the store at `dir` to `target` under `link-name` (`kimun.surface.store-io/link!`)."
  [dir link-name target cwd]
  (store-io/link! dir link-name target cwd))

(defn unlink!
  "Removes the link `link-name` from the store at `dir` (`kimun.surface.store-io/unlink!`)."
  [dir link-name]
  (store-io/unlink! dir link-name))

(defn links
  "The links of the store at `dir` (`kimun.surface.store-io/links`)."
  [dir]
  (store-io/links dir))

(defn linked-stores
  "Opens every reachable linked store of `dir` (`kimun.surface.store-io/linked-stores`)."
  ([dir] (store-io/linked-stores dir))
  ([dir opts] (store-io/linked-stores dir opts)))
