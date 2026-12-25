(ns kimun.contributor.interface.contributor
  "Who can answer a request for contributions (a model, or a stub that reads them from a file)
   and the registry that names them."
  (:require [kimun.contributor.machine :as machine]
            [kimun.contributor.port :as port]))

(defn check-request "Delegates to `kimun.contributor.port/check-request`; see the component interface." [& args] (apply port/check-request args))

(defn term-state "Delegates to `kimun.contributor.machine/term-state`; see the component interface." [& args] (apply machine/term-state args))

(defn advance! "Delegates to `kimun.contributor.machine/advance!`; see the component interface." [& args] (apply machine/advance! args))
