(ns kimun.proposition.interface
  "Public interface of the `declare` component sub-namespace `propositions`: delegating wrappers over `kimun.proposition.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.proposition.core :as impl]
            [kimun.proposition.properties :as properties]))

(defn properties "Delegates to `kimun.proposition.properties/properties`: what a statement brings and what was written about it or about a name." [& args] (apply properties/properties args))

(defn sharing "Delegates to `kimun.proposition.properties/sharing`: the statements that have every property asked for." [& args] (apply properties/sharing args))

(defn property-spec "Delegates to `kimun.proposition.properties/spec`: the property a NAME=VALUE names." [& args] (apply properties/spec args))

(def brought-names "`kimun.proposition.properties/brought-names`: the names of the properties a statement brings." properties/brought-names)

(defn about "Delegates to `kimun.proposition.core/about`; see the component interface." [& args] (apply impl/about args))

(defn about-path "Delegates to `kimun.proposition.core/about-path`; see the component interface." [& args] (apply impl/about-path args))

(defn members "Delegates to `kimun.proposition.core/members`; see the component interface." [& args] (apply impl/members args))

(defn terms "Delegates to `kimun.proposition.core/terms`; see the component interface." [& args] (apply impl/terms args))

(def shortest-id "`kimun.proposition.core/shortest-id`: the fewest characters of the start of an id that name a statement." impl/shortest-id)

(defn whole-id "Delegates to `kimun.proposition.core/whole-id`; see the component interface." [& args] (apply impl/whole-id args))

(defn whole-ref "Delegates to `kimun.proposition.core/whole-ref`; see the component interface." [& args] (apply impl/whole-ref args))
