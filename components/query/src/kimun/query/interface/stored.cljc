(ns kimun.query.interface.stored
  "A kernel `db` as database entities, and back."
  (:require [kimun.query.stored :as impl]))

(def queries "What to read to rebuild a state; see `kimun.query.stored/queries`." impl/queries)

(def empty-state "The state of an empty database." impl/empty-state)

(defn publication
  "`{:ops :state}` that turns the stored `state` into `value`."
  [state value]
  (impl/publication state value))

(defn read-state
  "The state stored, from the rows of `queries`."
  [rows]
  (impl/read-state rows))
