(ns kimun.amendment.interface.propagate
  "Public interface of the `declare` component sub-namespace `propagate`: delegating wrappers over `kimun.amendment.propagate` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.amendment.propagate :as impl]))

(defn propagation-plan "Delegates to `kimun.amendment.propagate/propagation-plan`; see the component interface." [& args] (apply impl/propagation-plan args))

(defn correction-form
  "Renders an append-only declarative review/correction form string from a `:correction-proposal` map (never deleting existing declarations)."
  [& args]
  (apply impl/correction-form args))
