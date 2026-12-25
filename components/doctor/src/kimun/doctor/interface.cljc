(ns kimun.doctor.interface
  "Public interface of the `doctor` component: delegating wrappers over
   `kimun.doctor.doctor` (`D2`: flat interface for 1-module brick)."
  (:require [kimun.doctor.doctor :as impl]))

(defn diagnose "Delegates to `kimun.doctor.doctor/diagnose`." [& args] (apply impl/diagnose args))

(defn lint-problems "Delegates to `kimun.doctor.doctor/lint-problems`." [& args] (apply impl/lint-problems args))
