(ns kimun.parse-contract.interface
  "Public interface of the `parse-contract` component: delegating wrappers over `kimun.parse-contract.core`; callers require only this namespace."
  (:require [kimun.parse-contract.core :as impl]))

(def components "Delegates to `kimun.parse-contract.core/components`; see the component interface." impl/components)

(def components-spec16 "Delegates to `kimun.parse-contract.core/components-spec16`; see the component interface." impl/components-spec16)

(defn contract "Delegates to `kimun.parse-contract.core/contract`; see the component interface." [& args] (apply impl/contract args))

(defn digest "Delegates to `kimun.parse-contract.core/digest`; see the component interface." [& args] (apply impl/digest args))

(defn record "Delegates to `kimun.parse-contract.core/record`; see the component interface." [& args] (apply impl/record args))

(defn consistent? "Delegates to `kimun.parse-contract.core/consistent?`; see the component interface." [& args] (apply impl/consistent? args))

(defn compare-recorded "Delegates to `kimun.parse-contract.core/compare-recorded`; see the component interface." [& args] (apply impl/compare-recorded args))

(defn reading "Delegates to `kimun.parse-contract.core/reading`; see the component interface." [& args] (apply impl/reading args))

(defn known? "Delegates to `kimun.parse-contract.core/known?`; see the component interface." [& args] (apply impl/known? args))
