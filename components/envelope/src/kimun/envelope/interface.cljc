(ns kimun.envelope.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.envelope.core :as impl]))

(defn exit-code "Delegates to `kimun.envelope.core/exit-code`; see the component interface." [& args] (apply impl/exit-code args))

(defn failure "Delegates to `kimun.envelope.core/failure`; see the component interface." [& args] (apply impl/failure args))

(defn ok "Delegates to `kimun.envelope.core/ok`; see the component interface." [& args] (apply impl/ok args))

(defn type-name "Delegates to `kimun.envelope.core/type-name`; see the component interface." [& args] (apply impl/type-name args))

(defn safe-data
  "Evaluated Clojure data turned into data that prints in JSON and EDN."
  [& args]
  (apply impl/safe-data args))

(defn notice! "Delegates to `kimun.envelope.core/notice!`; see the component interface." [& args] (apply impl/notice! args))

(defn collecting-notices "Delegates to `kimun.envelope.core/collecting-notices`; see the component interface." [& args] (apply impl/collecting-notices args))
