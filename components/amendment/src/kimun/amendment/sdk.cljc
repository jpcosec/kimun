(ns kimun.amendment.sdk
  "SDK functions that plan amendments: what an edit degrades and the form that amends a proposition."
  (:require [kimun.amendment.interface.amend :as amend]
            [kimun.amendment.interface.propagate :as propagate]
            [kimun.kernel.interface.err :as err]
            [kimun.source-reading.interface.project :as project]))

(def ^:private catalog
  [{:name "propagation-plan"
    :signature "(propagation-plan edited-path) | (propagation-plan edited-path before-rows)"
    :category "support"
    :read-only true
    :doc "What an edit ALREADY MADE to `edited-path` left behind, read from the file as it is on disk now: the anchors in that file that no longer resolve or changed (anchor degradations), where that goes (Sostén downstream consequences) and non-destructive `:correction-proposal` entries. It does not try an edit and is not a what-if: with the file as it is at the commit kimun compares with (stores seen, else HEAD) the plan is empty. To ask what would stop being backed if a source stopped saying something there is no form yet; (backing {:node ref}) lists the supports a node has now, each one independent of the others."
    :example "(propagation-plan \"docs/spec.md\")"}
   {:name "diagram-amend-form"
    :signature "(diagram-amend-form prop action args)"
    :category "views"
    :read-only true
    :doc "Build an append-only declarative amendment (`:redirect`, `:retype`, `:rename`) with `:replaces` and `:reason` without rewriting history. There is no `:retract`: to take a proposition out, remove the form that declares it (`kimun declare remove --to FILE 'FORM'`); any other action is amend/unknown-action."
    :example "(diagram-amend-form prop :retype {:relation \"refines\" :reason \"more specific\"})"}])

(defn- fns
  "The functions of the `amendment` group over the session context."
  [{:keys [root cache-opts]}]
  (let [support-input #(project/support-input root cache-opts)]
      {'propagation-plan
       (fn
         ([edited-path] (let [[ps rows] (support-input)]
                          (propagate/propagation-plan ps nil rows edited-path)))
         ([edited-path before-rows] (let [[ps rows] (support-input)]
                                      (propagate/propagation-plan ps before-rows rows edited-path))))

       'diagram-amend-form
       (fn [prop action args]
         (case action
           :redirect (amend/redirect-form prop args (:reason args))
           :retype (amend/retype-form prop (:relation args) (:reason args) args)
           :rename (amend/rename-form prop args (:reason args))
           (err/raise :amend/unknown-action (str "unknown amend action: " (pr-str action)) {:action action})))}))

(def group
  "The `amendment` functions of the SDK: `{:name :catalog :fns}`."
  {:name "amendment"
   :catalog catalog
   :fns fns})
