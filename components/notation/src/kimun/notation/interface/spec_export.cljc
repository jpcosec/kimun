(ns kimun.notation.interface.spec-export
  "Public interface of the `notation` component sub-namespace `spec-export`: delegating wrappers over `kimun.notation.spec-export` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.notation.spec-export :as impl]))

(def projection-descriptor "Delegates to `kimun.notation.spec-export/projection-descriptor`; see the component interface." impl/projection-descriptor)
