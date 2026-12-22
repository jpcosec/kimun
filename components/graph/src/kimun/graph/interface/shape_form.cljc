(ns kimun.graph.interface.shape-form
  "Public interface of `kimun.graph.shape-form`: the statements of a node shape form."
  (:require [kimun.graph.shape-form :as impl]))

(defn shape-statements "Delegates to `kimun.graph.shape-form/shape-statements`; see the component interface." [& args] (apply impl/shape-statements args))
