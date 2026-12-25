(ns kimun.graph-analysis.interface.graph-analysis
  "Whole-graph questions and the node-link snapshot of a graph."
  (:require [kimun.graph-analysis.analysis :as analysis]
            [kimun.graph-analysis.io :as io]))

(defn cycles "Delegates to `kimun.graph-analysis.analysis/cycles`; see the component interface." [& args] (apply analysis/cycles args))

(defn path-between "Delegates to `kimun.graph-analysis.analysis/path-between`; see the component interface." [& args] (apply analysis/path-between args))

(def projection-descriptor "Delegates to `kimun.graph-analysis.io/projection-descriptor`; see the component interface." io/projection-descriptor)
