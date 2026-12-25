(ns kimun.kernel.interface.canon
  "Public interface of the `kernel` component sub-namespace `canon`: delegating wrappers over `kimun.kernel.canon` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.kernel.canon :as impl]))

(def CanonicalHost "Delegates to `kimun.kernel.canon/CanonicalHost`; see the component interface." impl/CanonicalHost)

(defn canon-str "Delegates to `kimun.kernel.canon/canon-str`; see the component interface." [& args] (apply impl/canon-str args))

(defn digest "Delegates to `kimun.kernel.canon/digest`; see the component interface." [& args] (apply impl/digest args))

(defn normalize "Delegates to `kimun.kernel.canon/normalize`; see the component interface." [& args] (apply impl/normalize args))
