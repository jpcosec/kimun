(ns kimun.doctor.interface
  "Public interface of the `doctor` component, the two diagnoses of kimun: the installation
   (`kimun doctor`) and the knowledge base of a project (`kimun check` with no name)."
  (:require [kimun.doctor.base :as base]
            [kimun.doctor.command :as command]
            [kimun.doctor.installation :as installation]))

(def spec
  "The options of `kimun check` with no name (`kimun.doctor.command/spec`)."
  command/spec)

(defn diagnose-installation
  "Delegates to `kimun.doctor.installation/diagnose`: the installation as seen from a directory."
  [& args]
  (apply installation/diagnose args))

(defn check-base
  "Delegates to `kimun.doctor.base/check`: the findings of the knowledge base of a project, by part."
  [& args]
  (apply base/check args))

(defn doctor-command
  "Delegates to `kimun.doctor.command/doctor`: `kimun doctor` as a command, `[sub args opts ctx]`."
  [& args]
  (apply command/doctor args))

(defn check-command
  "Delegates to `kimun.doctor.command/check`: `kimun check` with no name as a command, `[opts ctx]`."
  [& args]
  (apply command/check args))

(defn lint-problems "Delegates to `kimun.doctor.base/lint-problems`; see the component interface." [& args] (apply base/lint-problems args))
