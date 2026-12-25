(ns kimun.kernel.interface.ref
  "Public interface of the `kernel` component sub-namespace `ref`: delegating wrappers over `kimun.kernel.ref` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.kernel.ref :as impl]))

(defn endpoint-ref "Delegates to `kimun.kernel.ref/endpoint-ref`; see the component interface." [& args] (apply impl/endpoint-ref args))

(defn label "Delegates to `kimun.kernel.ref/label`; see the component interface." [& args] (apply impl/label args))

(defn node-id "Delegates to `kimun.kernel.ref/node-id`; see the component interface." [& args] (apply impl/node-id args))

(defn parse "Delegates to `kimun.kernel.ref/parse`; see the component interface." [& args] (apply impl/parse args))

(defn render "Delegates to `kimun.kernel.ref/render`; see the component interface." [& args] (apply impl/render args))
