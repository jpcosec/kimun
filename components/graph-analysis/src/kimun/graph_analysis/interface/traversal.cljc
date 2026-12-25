(ns kimun.graph-analysis.interface.traversal
  "Questions asked of a project's whole graph."
  (:refer-clojure :exclude [descendants parents])
  (:require [kimun.graph-analysis.traversal :as impl]))

(defn edges-from "Delegates to `kimun.graph-analysis.traversal/edges-from`; see the component interface." [& args] (apply impl/edges-from args))

(defn edges-to "Delegates to `kimun.graph-analysis.traversal/edges-to`; see the component interface." [& args] (apply impl/edges-to args))

(defn node-detail "Delegates to `kimun.graph-analysis.traversal/node-detail`; see the component interface." [& args] (apply impl/node-detail args))

(defn neighbors "Delegates to `kimun.graph-analysis.traversal/neighbors`; see the component interface." [& args] (apply impl/neighbors args))

(defn descendants "Delegates to `kimun.graph-analysis.traversal/descendants`; see the component interface." [& args] (apply impl/descendants args))

(defn parents "Delegates to `kimun.graph-analysis.traversal/parents`; see the component interface." [& args] (apply impl/parents args))

(defn roots "Delegates to `kimun.graph-analysis.traversal/roots`; see the component interface." [& args] (apply impl/roots args))

(defn find-nodes "Delegates to `kimun.graph-analysis.traversal/find-nodes`; see the component interface." [& args] (apply impl/find-nodes args))

(defn resolve-names "Delegates to `kimun.graph-analysis.traversal/resolve-names`; see the component interface." [& args] (apply impl/resolve-names args))
