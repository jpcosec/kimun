(ns kimun.proposition.interface
  "Public interface of the `declare` component sub-namespace `propositions`: delegating wrappers over `kimun.proposition.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.proposition.core :as impl]))

(defn about "Delegates to `kimun.proposition.core/about`; see the component interface." [& args] (apply impl/about args))

(defn about-path "Delegates to `kimun.proposition.core/about-path`; see the component interface." [& args] (apply impl/about-path args))

(defn members "Delegates to `kimun.proposition.core/members`; see the component interface." [& args] (apply impl/members args))

(defn terms "Delegates to `kimun.proposition.core/terms`; see the component interface." [& args] (apply impl/terms args))
