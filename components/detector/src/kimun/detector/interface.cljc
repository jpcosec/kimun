(ns kimun.detector.interface
  "Public interface of the `detector` component: delegating wrappers over
   `kimun.detector.detector` (flat interface)."
  (:require [kimun.detector.detector :as impl]
            [kimun.detector.health :as health]
            [kimun.detector.heartbeat :as heartbeat]))

(defn close-detector! "Delegates to `kimun.detector.detector/close-detector!`." [& args] (apply impl/close-detector! args))
(defn detector-status "Delegates to `kimun.detector.detector/detector-status`." [& args] (apply impl/detector-status args))
(defn open-detector "Delegates to `kimun.detector.detector/open-detector`." [& args] (apply impl/open-detector args))
(defn tick! "Delegates to `kimun.detector.detector/tick!`." [& args] (apply impl/tick! args))
(defn health "Delegates to `kimun.detector.health/health`." [& args] (apply health/health args))
(defn run-heartbeat! "Delegates to `kimun.detector.heartbeat/run-heartbeat!`." [& args] (apply heartbeat/run-heartbeat! args))
