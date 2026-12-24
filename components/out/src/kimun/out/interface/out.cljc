(ns kimun.out.interface.out
  "Public interface of the `out` component sub-namespace `out`: delegating wrappers over `kimun.out.out` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.out.out :as impl]))

(defn emit "Delegates to `kimun.out.out/emit`; see the component interface." [& args] (apply impl/emit args))
