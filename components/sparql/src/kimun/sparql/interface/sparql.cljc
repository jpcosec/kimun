(ns kimun.sparql.interface.sparql
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.sparql.project :as project]
            [kimun.sparql.core :as impl]))

(defn query
  "Delegates to `kimun.sparql.core/query`; see the component interface."
  [& args]
  (apply impl/query args))

(defn query-project "Delegates to `kimun.sparql.project/query-project`; see the component interface." [& args] (apply project/query-project args))
