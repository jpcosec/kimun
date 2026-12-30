(ns kimun.vocabulary.sdk
  "SDK functions over the vocabularies: reasoning and their overlaps."
  (:require [kimun.kernel.interface.err :as err]
            [kimun.host.interface :as host]
            [kimun.reasoner.interface :as reasoner]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.vocabulary.interface.vocabulary :as vocabulary]
            [kimun.vocabulary.overlaps :as overlaps]))

(def ^:private catalog
  [{:name "vocab-overlaps"
    :signature "(vocab-overlaps) | (vocab-overlaps {:prefixes [...]})"
    :category "semantic"
    :read-only true
    :doc "Measure local-name and English-label overlaps across compiled vocab.* contexts (or those named in :prefixes), returning [{:key :terms [{:ref :kind :label}] :asserted [...]}] sorted by :key."
    :example "(vocab-overlaps {:prefixes [\"dc\" \"dcterms\"]})"}
   {:name "reason"
    :signature "(reason) | (reason {:profile :rdfs|:owlrl})"
    :category "semantic"
    :read-only false
    :doc "Export the live session without prior owlrl assertions to TriG, run owlrl (profile :owlrl default or :rdfs) through the semantic adapter, retract prior owlrl assertions, and assert the inferred propositions as :calculated :by \"owlrl <version>\" in context kimun.reasoned (skipping any proposition marked with correct!). Each inferred proposition the adapter explains also carries :rule (the OWL 2 RL / RDFS rule name, e.g. \"cax-sco\") and :premises (the ids of the propositions its premises say, asserted or deduced in the same run; premises no proposition says are listed as printed terms in :premises-unmapped). Deductions the adapter cannot explain are asserted without those keys."
    :example "(reason)"}])

(defn- fns
  "The functions of the `vocabulary` group over the session context."
  [{:keys [session-box allow-writes?]}]
  (let [ensure-writable! (fn [op] (err/ensure-writable! allow-writes? op))
        current-db #(session/box-db session-box)]
      {'reason
       (fn
         ([] (let [_ (ensure-writable! "reason")
                   {:keys [ops result]} (reasoner/reason-ops host/host (current-db) (semantic/engine) {:grammar-db (vocabulary/grammar-db)})]
               (when (seq ops) (session/transact! @session-box ops))
               result))
         ([opts] (let [_ (ensure-writable! "reason")
                       {:keys [ops result]} (reasoner/reason-ops host/host (current-db) (semantic/engine) (assoc (or opts {}) :grammar-db (vocabulary/grammar-db)))]
                   (when (seq ops) (session/transact! @session-box ops))
                   result)))

       'vocab-overlaps
       (fn
         ([] (overlaps/compute-overlaps {}))
         ([opts] (overlaps/compute-overlaps (or opts {}))))}))

(def group
  "The `vocabulary` functions of the SDK: `{:name :catalog :fns}`."
  {:name "vocabulary"
   :catalog catalog
   :fns fns})
