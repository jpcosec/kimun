(ns kimun.include.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.include.core :as impl]))

(defn config-plan "Delegates to `kimun.include.core/config-plan`; see the component interface." [& args] (apply impl/config-plan args))

(defn drift "Delegates to `kimun.include.core/drift`; see the component interface." [& args] (apply impl/drift args))

(defn findings-summary "Delegates to `kimun.include.core/findings-summary`; see the component interface." [& args] (apply impl/findings-summary args))

(defn git-out "Delegates to `kimun.include.core/git-out`; see the component interface." [& args] (apply impl/git-out args))

(def include-file "Delegates to `kimun.include.core/include-file`; see the component interface." impl/include-file)

(defn managed-block "Delegates to `kimun.include.core/managed-block`; see the component interface." [& args] (apply impl/managed-block args))

(defn merge-block "Delegates to `kimun.include.core/merge-block`; see the component interface." [& args] (apply impl/merge-block args))

(defn repo-root "Delegates to `kimun.include.core/repo-root`; see the component interface." [& args] (apply impl/repo-root args))
