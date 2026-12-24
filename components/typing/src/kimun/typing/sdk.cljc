(ns kimun.typing.sdk
  "The concept members of the SDK: `members-under`."
  (:require [kimun.session.interface.session :as session]
            [kimun.typing.interface.members :as members-of]))

(def ^:private catalog
  [{:name "members-under"
    :signature "(members-under concept)"
    :category "graph"
    :read-only true
    :doc "The members of a concept or class and of every concept under it, sorted: the A of each isa/rdf:type proposition whose B falls under the concept by the dotted hierarchy, rdfs:subClassOf, skos:broader/narrower (transitively) or skos:exactMatch (kimun.lib.typing.members)."
    :example "(members-under \"UI.view\")"}])

(defn- fns
  "The functions of the `typing` group over the session context."
  [{:keys [session-box]}]
  (let [current-db #(session/box-db session-box)]
      {'members-under
       (fn [concept] (members-of/members-under (current-db) (str concept)))}))

(def group
  "The `typing` functions of the SDK: `{:name :catalog :fns}`."
  {:name "typing"
   :catalog catalog
   :fns fns})
