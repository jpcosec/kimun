(ns kimun.scxml.interface
  "Public interface of the `scxml` component: SCXML terms and the pure lifecycle
   machine evaluator (machines from propositions, structural checks, transition,
   retract, undo and change checking). The implementation lives in
   `kimun.scxml.machine`; callers require only this namespace."
  (:require [kimun.scxml.machine :as impl]))

(defn standing
  "The propositions of `db` that no proposition `:replaces`, in document order."
  [db]
  (impl/standing db))

(defn machine-ids
  "The sorted names of the terms of `db` typed `vocab.scxml/scxml`."
  [db]
  (impl/machine-ids db))

(defn machines
  "Every state machine of `db`, sorted by id."
  [db]
  (impl/machines db))

(defn check-machines
  "`check-machine` over every machine of `db`, plus shared state/binding findings."
  [db]
  (impl/check-machines db))

(defn current-state
  "The state of `node` in machine `m` of `db`, as `kimun.scxml.machine/current-state`."
  [db m node]
  (impl/current-state db m node))

(defn transition
  "Evaluates, without writing, `event` on `subject` in `machine` of `db`; `opts`
   `:shape-results` answers the SHACL results a `\"conforms\"` cond judges."
  [db machine subject event & [opts]]
  (impl/transition db machine subject event opts))

(defn on-retract
  "`transition` on `retract-event`: what the retraction of `subject` closes it with."
  [db machine subject & [opts]]
  (impl/on-retract db machine subject opts))

(defn undo
  "How to undo the last state change of `subject` in `machine` without deleting history."
  [db machine subject]
  (impl/undo db machine subject))

(defn check-change
  "Whether proposition `new` of `db` is a valid change of state, as
   `kimun.scxml.machine/check-change`."
  [db new]
  (impl/check-change db new))

(defn check-changes
  "Every invalid change of state in `db`."
  [db]
  (impl/check-changes db))

;; Used from outside the workspace (legos reads a machine to show which events a state accepts).
(defn machine
  "The state machine `id` of `db` as data, or nil when `id` is not a machine."
  [db id]
  (impl/machine db id))

(defn check-machine
  "The structural findings of machine `m` (a `machine` map)."
  [m]
  (impl/check-machine m))
