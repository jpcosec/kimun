(ns kimun.kernel.interface.err
  "Public interface of the `kernel` component sub-namespace `err`: delegating wrappers over `kimun.kernel.err` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.kernel.err :as impl]))

(defn raise "Delegates to `kimun.kernel.err/raise`; see the component interface." [& args] (apply impl/raise args))

(defmacro rescue "Delegates to `kimun.kernel.err/rescue`; see the component interface." [& args] `(impl/rescue ~@args))

(defmacro rescue-any "Delegates to `kimun.kernel.err/rescue-any`; see the component interface." [& args] `(impl/rescue-any ~@args))

(defn ensure-writable! "Delegates to `kimun.kernel.err/ensure-writable!`; see the component interface." [& args] (apply impl/ensure-writable! args))
