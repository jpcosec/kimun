(ns kimun.graph-analysis.interface.graph-analysis
  "Whole-graph questions and the node-link snapshot of a graph."
  (:require [kimun.graph-analysis.analysis :as analysis]
            [kimun.graph-analysis.io :as io]))

(defn central "Delegates to `kimun.graph-analysis.analysis/central`; see the component interface." [& args] (apply analysis/central args))

(defn components "Delegates to `kimun.graph-analysis.analysis/components`; see the component interface." [& args] (apply analysis/components args))

(defn cycles "Delegates to `kimun.graph-analysis.analysis/cycles`; see the component interface." [& args] (apply analysis/cycles args))

(defn isolated "Delegates to `kimun.graph-analysis.analysis/isolated`; see the component interface." [& args] (apply analysis/isolated args))

(defn layers "Delegates to `kimun.graph-analysis.analysis/layers`; see the component interface." [& args] (apply analysis/layers args))

(defn path-between "Delegates to `kimun.graph-analysis.analysis/path-between`; see the component interface." [& args] (apply analysis/path-between args))

(defn similar-to "Delegates to `kimun.graph-analysis.analysis/similar-to`; see the component interface." [& args] (apply analysis/similar-to args))

(def projection-descriptor "Delegates to `kimun.graph-analysis.io/projection-descriptor`; see the component interface." io/projection-descriptor)

(defn to-node-link "Delegates to `kimun.graph-analysis.io/to-node-link`; see the component interface." [& args] (apply io/to-node-link args))
