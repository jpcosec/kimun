(ns kimun.ontology-bridge.interface
  "Public interface of the `ontology-bridge` component: declarative bridges between ontology
   contexts and the in-memory `what-if` dry run."
  (:require [kimun.ontology-bridge.bridge :as bridge]
            [kimun.ontology-bridge.what-if :as wif]))

(defn make-bridge "Delegates to `kimun.ontology-bridge.bridge/make-bridge`." [& args] (apply bridge/make-bridge args))
(defn validate-bridge "Delegates to `kimun.ontology-bridge.bridge/validate-bridge`." [& args] (apply bridge/validate-bridge args))
(defn apply-bridge "Delegates to `kimun.ontology-bridge.bridge/apply-bridge`." [& args] (apply bridge/apply-bridge args))
(defn bridge->ring3-descriptor "Delegates to `kimun.ontology-bridge.bridge/bridge->ring3-descriptor`." [& args] (apply bridge/bridge->ring3-descriptor args))

(defn what-if "Delegates to `kimun.ontology-bridge.what-if/what-if`." [& args] (apply wif/what-if args))
