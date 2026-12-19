(ns kimun.doctor.interface
  "Public interface of the `doctor` component: delegating wrapper over
   `kimun.doctor.doctor/diagnose` (`D2`: flat interface for 1-module brick)."
  (:require [kimun.doctor.doctor :as impl]))

(defn diagnose "Delegates to `kimun.doctor.doctor/diagnose`." [& args] (apply impl/diagnose args))
