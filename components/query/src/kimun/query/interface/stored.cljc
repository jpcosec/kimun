(ns kimun.query.interface.stored
  "A kernel `db` as database entities, and back."
  (:require [kimun.query.stored :as impl]))

(def attributes "The attributes whose datoms rebuild a state." impl/attributes)

(def empty-state "The state of an empty database." impl/empty-state)

(defn publication
  "`{:ops :state}` that turns the stored `state` into `value`."
  [state value]
  (impl/publication state value))

(defn read-state
  "The state stored, from `{eid {attr value}}` of the datoms of `attributes`."
  [entities]
  (impl/read-state entities))
