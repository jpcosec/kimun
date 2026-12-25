(ns kimun.command.commands.doctor
  "The `kimun doctor` CLI command: runs unified diagnostics over declarations,
   anchors, packages, include boundary, models/SCXML/types, Markdown links, and
   generated documents, classifying findings into `expected | repairable | error`."
  (:require [kimun.envelope.interface :as env]
            [kimun.kernel.interface.err :as err]
            [kimun.doctor.interface :as doctor]))

(def spec
  "Options of the `doctor` group (merged by `kimun.command.core`)."
  {:strict {:desc "Fail with exit code 3 when repairable findings are present" :coerce :boolean}
   :only {:ref "SEVERITY" :desc "Filter findings to expected, repairable, or error"}
   :full {:desc "Inspect every node/anchor without scope filtering (stores sense, health, heartbeat); doctor: one finding per case" :coerce :boolean}})

(defn dispatch
  "Runs `kimun doctor [run|check] [--strict] [--full] [--only expected|repairable|error]`."
  [sub args opts {:keys [cwd]}]
  (when (and (some? sub) (not (#{"run" "check"} sub)))
    (err/raise :cli/usage
               (str "unknown subcommand `doctor " sub "`; omit subcommand or pass `check`")
               {:group "doctor" :subcommand sub}))
  (when (seq args)
    (err/raise :cli/usage "`doctor` takes no positional arguments" {:group "doctor" :args args}))
  (let [rep (doctor/diagnose (or cwd ".") (cond-> {}
                                           (:sdk opts) (assoc :sdk (:sdk opts))
                                           (:only opts) (assoc :only (:only opts))
                                           (:full opts) (assoc :full true)))
        {:keys [error repairable groups]} (:summary rep)
        fail? (or (pos? error) (and (:strict opts) (pos? repairable)))]
    (if fail?
      (env/failure :doctor/failed
                   (str "doctor found " error " error(s)"
                        (when (:error groups) (str " from " (:error groups) " cause(s)"))
                        " and " repairable " repairable issue(s)")
                   rep
                   3)
      (env/ok "doctor" {:data rep}))))
