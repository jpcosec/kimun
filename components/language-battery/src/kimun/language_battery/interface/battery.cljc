(ns kimun.language-battery.interface.battery
  "The battery of formal languages: whether kimun's graph can write each language, give it
   back unchanged and run it as its reference implementation does."
  (:require [kimun.language-battery.core :as core]
            [kimun.language-battery.report :as report]))

(defn run
  "Runs the battery: `{:battery :levels :languages :oracles :rows :summary …}`, a row per
   language and level with its result (an outcome of EARL), why, and the checks it made.
   `opts`: `:languages` names to keep only those. See `kimun.language-battery.core/run`."
  ([] (core/run))
  ([opts] (core/run opts)))

(defn language-names
  "The names of the languages of the battery, in its order."
  []
  (core/language-names))

(defn text
  "The answer of `run` as a text that reads without knowing kimun."
  [answer]
  (report/text answer))
