(ns kimun.amendment.interface.amend
  "Public interface of the `declare` component sub-namespace `amend`: delegating wrappers over `kimun.amendment.amend` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.amendment.amend :as impl]))

(defn redirect-form "Delegates to `kimun.amendment.amend/redirect-form`; see the component interface." [& args] (apply impl/redirect-form args))

(defn rename-form "Delegates to `kimun.amendment.amend/rename-form`; see the component interface." [& args] (apply impl/rename-form args))

(defn retype-form "Delegates to `kimun.amendment.amend/retype-form`; see the component interface." [& args] (apply impl/retype-form args))
