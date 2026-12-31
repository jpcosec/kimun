(ns kimun.proposition.interface
  "Public interface of the `declare` component sub-namespace `propositions`: delegating wrappers over `kimun.proposition.core` for the vars used outside the component; callers require only this namespace."
  (:require [kimun.proposition.core :as impl]
            [kimun.proposition.properties :as properties]
            [kimun.proposition.validity :as validity]))

(defn validity "Delegates to `kimun.proposition.validity/validity`: the statements that are not in force on the date asked, each with why." [& args] (apply validity/validity args))

(defn not-in-force "Delegates to `kimun.proposition.validity/not-in-force`: the same, from an instant and what the publications say." [& args] (apply validity/not-in-force args))

(defn in-force "Delegates to `kimun.proposition.validity/in-force`: the statements a validity leaves in." [& args] (apply validity/in-force args))

(defn with-replaced "Delegates to `kimun.proposition.validity/with-replaced`: a `not-in-force` answer with what `:replaces` takes out added." [& args] (apply validity/with-replaced args))

(defn standing-validity "Delegates to `kimun.proposition.validity/standing-validity`: `validity` with what `:replaces` takes out added — the one notion of standing." [& args] (apply validity/standing-validity args))

(defn left-out "Delegates to `kimun.proposition.validity/left-out`: what an answer says of the statements left out." [& args] (apply validity/left-out args))

(defn left-out-lines "Delegates to `kimun.proposition.validity/left-out-lines`: the same as lines of text." [& args] (apply validity/left-out-lines args))

(defn why-text "Delegates to `kimun.proposition.validity/why-text`: why a statement is not in force, in one sentence." [& args] (apply validity/why-text args))

(defn rule-name "Delegates to `kimun.proposition.validity/rule-name`: the name of the rule a statement says there is." [& args] (apply validity/rule-name args))

(defn properties "Delegates to `kimun.proposition.properties/properties`: what a statement brings and what was written about it or about a name." [& args] (apply properties/properties args))

(defn sharing "Delegates to `kimun.proposition.properties/sharing`: the statements that have every property asked for." [& args] (apply properties/sharing args))

(defn property-spec "Delegates to `kimun.proposition.properties/spec`: the property a NAME=VALUE names." [& args] (apply properties/spec args))

(def brought-names "`kimun.proposition.properties/brought-names`: the names of the properties a statement brings." properties/brought-names)

(defn about "Delegates to `kimun.proposition.core/about`; see the component interface." [& args] (apply impl/about args))

(defn about-path "Delegates to `kimun.proposition.core/about-path`; see the component interface." [& args] (apply impl/about-path args))

(defn members "Delegates to `kimun.proposition.core/members`; see the component interface." [& args] (apply impl/members args))

(defn source-anchor-paths "Delegates to `kimun.proposition.core/source-anchor-paths`; see the component interface." [& args] (apply impl/source-anchor-paths args))

(defn terms "Delegates to `kimun.proposition.core/terms`; see the component interface." [& args] (apply impl/terms args))

(def shortest-id "`kimun.proposition.core/shortest-id`: the fewest characters of the start of an id that name a statement." impl/shortest-id)

(defn whole-id "Delegates to `kimun.proposition.core/whole-id`; see the component interface." [& args] (apply impl/whole-id args))

(defn whole-ref "Delegates to `kimun.proposition.core/whole-ref`; see the component interface." [& args] (apply impl/whole-ref args))
