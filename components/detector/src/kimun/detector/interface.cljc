(ns kimun.detector.interface
  "Public interface of the `detector` component: delegating wrappers over
   `kimun.detector.detector` (`D2`: flat interface for 1-module brick)."
  (:require [kimun.detector.detector :as impl]))

(defn close-detector! "Delegates to `kimun.detector.detector/close-detector!`." [& args] (apply impl/close-detector! args))
(defn detector-status "Delegates to `kimun.detector.detector/detector-status`." [& args] (apply impl/detector-status args))
(defn open-detector "Delegates to `kimun.detector.detector/open-detector`." [& args] (apply impl/open-detector args))
(defn tick! "Delegates to `kimun.detector.detector/tick!`." [& args] (apply impl/tick! args))
