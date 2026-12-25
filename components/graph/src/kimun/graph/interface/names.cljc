(ns kimun.graph.interface.names
  "Public interface of the `graph` component sub-namespace `names`: how an unknown name is answered."
  (:require [kimun.graph.names :as impl]))

(defn similar "Delegates to `kimun.graph.names/similar`; see the component interface." [& args] (apply impl/similar args))

(defn and-similar "Delegates to `kimun.graph.names/and-similar`; see the component interface." [& args] (apply impl/and-similar args))
