(ns kimun.extractor.interface
  "Public interface of the `extractor` component: delegating wrappers over `kimun.extractor.extract`; callers require only this namespace."
  (:require [kimun.extractor.extract :as extract]))

(defn extract "Delegates to `kimun.extractor.extract/extract`; see the component interface." [& args] (apply extract/extract args))

(defn extract-raw "Delegates to `kimun.extractor.extract/extract-raw`; see the component interface." [& args] (apply extract/extract-raw args))
