(ns kimun.ontology-bridge.what-if
  "Pure in-memory REPL `what-if` dry-run engine (`T8`) over immutable `graph.db`:
   evaluates candidate `:propositions`, `:specir-forms`, or `:bridge` without
   touching disk or mutating any session atom, returning
   `{:conforms bool :violations [...] :lost [...] :diff {...} :dry-run true :candidate ...}`."
  (:require [kimun.graph.interface.db :as db]
            [kimun.ontology-bridge.bridge :as bridge]
            [kimun.rdf.interface.specir-project :as specir-rdf]
            [kimun.specir-core.interface :as specir]))

(defn- prop-ids
  "Set of proposition `:id`s in `d`."
  [d]
  (set (keep :id (:propositions d))))

(defn- prop-diff
  "Structural diff between `before-db` and `after-db`."
  [before-db after-db]
  (let [before-ids (prop-ids before-db)
        after-ids (prop-ids after-db)
        added (filterv #(not (contains? before-ids (:id %))) (:propositions after-db))
        removed (filterv #(not (contains? after-ids (:id %))) (:propositions before-db))]
    {:added-propositions added
     :removed-propositions removed
     :added-count (count added)
     :removed-count (count removed)}))

(defn what-if
  "Evaluates `candidate` in memory over immutable `base-db` under `host` without
   writing to disk or mutating any session state. Supported candidate keys:
   - `:propositions`: seq of `:assert` / `:def-relation` ops (or `{:r :a :b :context}` maps)
   - `:specir-forms`: seq of `specir.core` spec form maps
   - `:bridge`: declarative bridge map (`kimun.ontology-bridge.bridge/make-bridge`)
   Options: `:validate-shacl?` (default false), `:files-affected` (default `[]`)."
  ([host base-db candidate] (what-if host base-db candidate {}))
  ([host base-db candidate {:keys [validate-shacl? files-affected] :or {validate-shacl? false files-affected []}}]
   (let [base-db (or base-db (db/empty-db))
         {:keys [propositions specir-forms bridge]} candidate
         ;; Apply candidate propositions
         d1 (if (seq propositions)
              (let [ops (mapv #(if (:op %) % (assoc % :op :assert)) propositions)]
                (db/transact base-db host ops))
              base-db)
         ;; Apply candidate specir.core forms
         d2 (if (seq specir-forms)
              (specir/compile-spec host d1 specir-forms)
              d1)
         specir-check (when (seq specir-forms)
                        (specir/check-spec d2))
         specir-rdf (when (and validate-shacl? (seq specir-forms))
                      (specir-rdf/validate-specir-rdf d2))
         ;; Apply candidate bridge
         bridge-res (when bridge
                      (bridge/apply-bridge host bridge d2 {:validate-shacl? validate-shacl?}))
         d3 (if bridge-res
              (let [tgt-props (get-in bridge-res [:data :propositions])
                    tgt-rels (distinct (map :r tgt-props))
                    rel-ops (for [r tgt-rels
                                  :when (not (get-in d2 [:relations r]))]
                              {:op :def-relation :relation r :doc (str "Bridge relation " r) :context (:to bridge)})
                    assert-ops (for [p tgt-props]
                                 {:op :assert :r (:r p) :a (:a p) :b (:b p) :context (:context p) :how :proposed :by (str "bridge " (:id bridge))})]
                (db/transact d2 host (vec (concat rel-ops assert-ops))))
              d2)
         violations (vec (concat
                          (:violations specir-check)
                          (when (and specir-rdf (not (:conforms specir-rdf)))
                            (:results specir-rdf))
                          (when (and (:shacl bridge-res) (not (get-in bridge-res [:shacl :conforms])))
                            (get-in bridge-res [:shacl :results]))))
         lost (vec (concat (:lost bridge-res)
                           (:lost specir-rdf)))
         diff (assoc (prop-diff base-db d3) :files-affected (vec files-affected))]
     {:dry-run true
      :conforms (empty? violations)
      :violations violations
      :lost lost
      :diff diff
      :db d3
      :candidate candidate})))
