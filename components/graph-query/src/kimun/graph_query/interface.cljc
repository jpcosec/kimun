(ns kimun.graph-query.interface
  "The Datalog queries of kimun answered by Datomic over a view of a db. Whoever
   opens a view closes it."
  (:require [kimun.graph-query.core :as impl]))

(defn open
  "A view with nothing in it; its database appears with the first query."
  []
  (impl/open))

(defn refresh!
  "Makes the next query of `view` answer over `db`."
  [view db]
  (impl/refresh! view db))

(defn q
  "The answer of `query` with `inputs` over `view`; raises `:datalog/*`."
  [view query & inputs]
  (impl/q view query inputs))

(defn pull
  "`pattern` of the entity `eid-or-ref` (id or `[attr value]`) in `view`, or nil."
  [view pattern eid-or-ref]
  (impl/pull view pattern eid-or-ref))

(defn omitted
  "`#{[id attr]}` of the values that do not fit in the view."
  [view]
  (impl/omitted view))

(defn close!
  "Closes `view` and frees its memory."
  [view]
  (impl/close! view))
