(ns kimun.runtime.interface.pod
  "Public interface of the `runtime` component sub-namespace `pod`: delegating wrappers over `kimun.runtime.pod` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.runtime.pod :as impl]))

(defn install-pod! "Delegates to `kimun.runtime.pod/install-pod!`; see the component interface." [& args] (apply impl/install-pod! args))

(defn resolved-pod "Delegates to `kimun.runtime.pod/resolved-pod`; see the component interface." [& args] (apply impl/resolved-pod args))
