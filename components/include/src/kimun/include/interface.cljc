(ns kimun.include.interface
  "Public interface: delegates to the implementation of this component."
  (:require [kimun.include.config :as config]
            [kimun.include.core :as impl]))

(defn config-plan "Delegates to `kimun.include.core/config-plan`; see the component interface." [& args] (apply impl/config-plan args))

(defn drift "Delegates to `kimun.include.core/drift`; see the component interface." [& args] (apply impl/drift args))

(defn findings-summary "Delegates to `kimun.include.core/findings-summary`; see the component interface." [& args] (apply impl/findings-summary args))

(defn generated-files "Delegates to `kimun.include.core/generated-files`; see the component interface." [& args] (apply impl/generated-files args))

(defn generated-globs "Delegates to `kimun.include.core/generated-globs`; see the component interface." [& args] (apply impl/generated-globs args))

(defn may-hold-generated? "Delegates to `kimun.include.core/may-hold-generated?`; see the component interface." [& args] (apply impl/may-hold-generated? args))

(defn visible-files "Delegates to `kimun.include.core/visible-files`; see the component interface." [& args] (apply impl/visible-files args))

(defn git-out "Delegates to `kimun.include.core/git-out`; see the component interface." [& args] (apply impl/git-out args))

(def include-file "Delegates to `kimun.include.core/include-file`; see the component interface." impl/include-file)

(defn managed-block "Delegates to `kimun.include.core/managed-block`; see the component interface." [& args] (apply impl/managed-block args))

(defn merge-block "Delegates to `kimun.include.core/merge-block`; see the component interface." [& args] (apply impl/merge-block args))

(defn repo-root "Delegates to `kimun.include.core/repo-root`; see the component interface." [& args] (apply impl/repo-root args))

(defn compile-glob "Delegates to `kimun.include.config/compile-glob`; see the component interface." [& args] (apply config/compile-glob args))

(defn diff "Delegates to `kimun.include.config/diff`; see the component interface." [& args] (apply config/diff args))

(defn managed-globs "Delegates to `kimun.include.config/managed-globs`; see the component interface." [& args] (apply config/managed-globs args))

(defn normalize-path "Delegates to `kimun.include.config/normalize-path`; see the component interface." [& args] (apply config/normalize-path args))

(defn parse "Delegates to `kimun.include.config/parse`; see the component interface." [& args] (apply config/parse args))

(defn plan "Delegates to `kimun.include.config/plan`; see the component interface." [& args] (apply config/plan args))
