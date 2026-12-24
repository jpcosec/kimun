(ns kimun.extractor.interface
  "Public interface of the `extractor` component: delegating wrappers over `kimun.extractor.extract`, `kimun.extractor.noise`; callers require only this namespace."
  (:require [kimun.extractor.extract :as extract]
            [kimun.extractor.noise :as noise]))

(defn extract "Delegates to `kimun.extractor.extract/extract`; see the component interface." [& args] (apply extract/extract args))

(defn extract-raw "Delegates to `kimun.extractor.extract/extract-raw`; see the component interface." [& args] (apply extract/extract-raw args))

(defn structural-noise "Delegates to `kimun.extractor.noise/structural-noise`; see the component interface." [& args] (apply noise/structural-noise args))

(defn noisy? "Delegates to `kimun.extractor.noise/noisy?`; see the component interface." [& args] (apply noise/noisy? args))

(defn describe "Delegates to `kimun.extractor.noise/describe`; see the component interface." [& args] (apply noise/describe args))
