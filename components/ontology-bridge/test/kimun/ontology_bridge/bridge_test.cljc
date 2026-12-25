(ns kimun.ontology-bridge.bridge-test
  "End-to-end `def-bridge` tests using a mini-BPMN -> SQL ontology fixture (T6):
   complete bridge (`:lost []` + pySHACL conforms), dropped rule (exact `:lost`),
   unknown term (validation error), and invalid mapping (`sh:Violation`)."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.ontology-bridge.bridge :as bridge-impl]
            [kimun.package-contract.interface :as contracts]
            [kimun.host.interface :as default-host]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(def ^:private host default-host/host)

(def ^:private bpmn-vocab
  #{"bpmn/task" "bpmn/sequence-flow" "bpmn/owner"})

(def ^:private sql-vocab
  #{"sql/table" "sql/foreign-key" "sql/column"})

(def ^:private sql-shapes-ttl
  (str "@prefix sh: <http://www.w3.org/ns/shacl#> .\n"
       "@prefix tgt: <urn:kimun:ctx:sql/> .\n\n"
       "tgt:TableShape a sh:NodeShape ;\n"
       "  sh:targetSubjectsOf tgt:table ;\n"
       "  sh:property [\n"
       "    sh:path tgt:column ;\n"
       "    sh:minCount 1 ;\n"
       "    sh:message \"Every SQL table must have at least one column.\"\n"
       "  ] .\n"))

(defn- mini-bpmn-db []
  (db/transact
   (db/empty-db)
   host
   [{:op :def-relation :relation "bpmn/task" :doc "BPMN task" :context "bpmn"}
    {:op :def-relation :relation "bpmn/sequence-flow" :doc "Flow edge" :context "bpmn"}
    {:op :def-relation :relation "bpmn/owner" :doc "Task owner" :context "bpmn"}
    {:op :assert :r "bpmn/task" :a 'ApproveOrder :b 'Task :context "bpmn"}
    {:op :assert :r "bpmn/sequence-flow" :a 'ApproveOrder :b 'ShipOrder :context "bpmn"}
    {:op :assert :r "bpmn/owner" :a 'ApproveOrder :b "finance" :context "bpmn"}]))

(deftest bridge-complete-partial-and-unknown-term-test
  (let [src (mini-bpmn-db)
        complete (bridge-impl/make-bridge
                  {:id 'bpmn->sql
                   :from "bpmn"
                   :to "sql"
                   :target-shapes-turtle sql-shapes-ttl
                   :rules [{:match-r "bpmn/task" :emit-r "sql/table"
                            :emit-extra (fn [p] [{:r "sql/column" :a (:a p) :b "id"}])}
                           {:match-r "bpmn/sequence-flow" :emit-r "sql/foreign-key"}
                           {:match-r "bpmn/owner" :emit-r "sql/column"}]})
        partial (bridge-impl/make-bridge
                 {:id 'bpmn->sql-partial
                  :from "bpmn"
                  :to "sql"
                  :rules [{:match-r "bpmn/task" :emit-r "sql/table"}
                          {:match-r "bpmn/owner" :emit-r "sql/column"}]})
        bad-term (bridge-impl/make-bridge
                  {:id 'bpmn->sql-bad
                   :from "bpmn"
                   :to "sql"
                   :rules [{:match-r "bpmn/nonexistent" :emit-r "sql/table"}]})]
    (testing "complete bridge produces zero loss and passes Ring 3 contract"
      (is (= [] (bridge-impl/validate-bridge complete bpmn-vocab sql-vocab)))
      (let [res (bridge-impl/apply-bridge host complete src)]
        (is (= [] (:lost res)))
        (is (= 4 (count (get-in res [:data :propositions])))))
      (let [ver (contracts/verify-ring3-projection (bridge-impl/bridge->ring3-descriptor host complete) src {})]
        (is (true? (:ok ver)) (pr-str ver))))

    (testing "dropped rule reports exact uncovered relation in :lost"
      (let [res (bridge-impl/apply-bridge host partial src)]
        (is (= 1 (count (:lost res))))
        (is (= "bpmn/sequence-flow" (:relation (first (:lost res)))))
        (is (= 1 (:count (first (:lost res)))))))

    (testing "unknown source/target term fails validate-bridge"
      (let [errs (bridge-impl/validate-bridge bad-term bpmn-vocab sql-vocab)]
        (is (seq errs))
        (is (some #(re-find #"bpmn/nonexistent" %) errs))))))

(deftest bridge-pyshacl-conformance-and-violation-test
  (let [semantic-ok? (try
                       (boolean (semantic/python-path))
                       (catch Throwable _ false))]
    (if-not semantic-ok?
      (println "SKIP bridge-pyshacl-conformance-and-violation-test: semantic adapter unavailable")
      (let [src (mini-bpmn-db)
            good (bridge-impl/make-bridge
                  {:id 'bpmn->sql-valid
                   :from "bpmn"
                   :to "sql"
                   :target-shapes-turtle sql-shapes-ttl
                   :rules [{:match-r "bpmn/task" :emit-r "sql/table"
                            :emit-extra (fn [p] [{:r "sql/column" :a (:a p) :b "id"}])}
                           {:match-r "bpmn/sequence-flow" :emit-r "sql/foreign-key"}
                           {:match-r "bpmn/owner" :emit-r "sql/column"}]})
            bad (bridge-impl/make-bridge
                 {:id 'bpmn->sql-invalid
                  :from "bpmn"
                  :to "sql"
                  :target-shapes-turtle sql-shapes-ttl
                  :rules [{:match-r "bpmn/task" :emit-r "sql/table"}
                          {:match-r "bpmn/sequence-flow" :emit-r "sql/foreign-key"}]})]
        (let [ok-res (bridge-impl/apply-bridge host good src {:validate-shacl? true})]
          (is (= [] (:lost ok-res)))
          (is (true? (get-in ok-res [:shacl :conforms])) (pr-str (:shacl ok-res))))
        (let [bad-res (bridge-impl/apply-bridge host bad src {:validate-shacl? true})]
          (is (false? (get-in bad-res [:shacl :conforms])) (pr-str (:shacl bad-res)))
          (is (seq (get-in bad-res [:shacl :results]))))))))
