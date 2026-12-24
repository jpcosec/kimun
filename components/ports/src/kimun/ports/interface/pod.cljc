(ns kimun.ports.interface.pod
  "Public interface of the `runtime` component sub-namespace `pod`: delegating wrappers over `kimun.ports.pod` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.ports.pod :as impl]))

(defn install-pod! "Delegates to `kimun.ports.pod/install-pod!`; see the component interface." [& args] (apply impl/install-pod! args))

(defn resolved-pod "Delegates to `kimun.ports.pod/resolved-pod`; see the component interface." [& args] (apply impl/resolved-pod args))
