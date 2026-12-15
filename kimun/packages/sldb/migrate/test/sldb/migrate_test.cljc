(ns sldb.migrate-test
  "Ring 4 contract verification test for quarantined `sldb/migrate`."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [kimun.declare.interface.declare :as declare]
            [kimun.pkg.interface.contracts :as contracts]
            [sldb.migrate :as migrate]))

(deftest ring-4-contract-test
  (let [manifest (edn/read-string (slurp "kimun/packages/sldb/migrate/pkg.edn"))
        sample {"contract" {"name" "sldb_kgdb_semantic_export" "version" 2}
                "models" [{"name" "WorkItemDoc" "path" "models.py"}]
                "documents" []
                "sections" []
                "semantic_dag" {"nodes" []}}
        ok-res (migrate/migrate-semantic-export sample)
        err-res (migrate/migrate-semantic-export {"contract" {"name" "other" "version" 9}})
        res (contracts/verify-ring4-face
             {:manifest manifest
              :ok-response ok-res
              :error-response err-res})]
    (is (true? (:ok res)) (pr-str (:findings res)))))

(deftest neutral-e2-compilers-determinism-eval-and-lost-test
  (testing "compile-store-yaml is deterministic, evals cleanly, and logs unmappable keys in :lost"
    (let [a (migrate/compile-store-yaml
             {"id" "desk" "title" "Desk Store" "version" 2
              "models" [{"name" "TaskDoc" "path" "models/task.py"} "AtomDoc"]
              "tags" ["zeta" "alpha"]
              "paths" ["desk/tasks" "desk/atoms"]
              "cache" {:dir ".sldb/cache"}
              "plugins" ["legacy"]})
          b (migrate/compile-store-yaml
             {:plugins ["legacy"]
              :paths ["desk/atoms" "desk/tasks"]
              :tags ["alpha" "zeta"]
              :cache {:dir ".sldb/cache"}
              :models ["AtomDoc" {:path "models/task.py" :name "TaskDoc"}]
              :version 2
              :title "Desk Store"
              :id "desk"})]
      (is (true? (:ok a)))
      (is (= (get-in a [:data :text]) (get-in b [:data :text])))
      (is (= #{"cache" "plugins"} (into #{} (map :key) (get-in a [:data :lost]))))
      (let [evaled (declare/read-project [{:file "kimun/store.clj" :text (get-in a [:data :text])}])]
        (is (= "sldb.store" (:context (first evaled))))
        (is (>= (count (:propositions (first evaled))) 7)))
      (is (false? (:ok (migrate/compile-store-yaml ["not-a-map"]))))))

  (testing "compile-relations emits valid `(relation ...)` forms, deterministic order, and logs constraints"
    (let [r1 (migrate/compile-relations
              {"depends_on" {:doc "A depends on B" :kind :object :cardinality "many_to_many"}
               "has_title" {"description" "Title of node" "kind" "property" "validator" "non_empty"}})
          r2 (migrate/compile-relations
              [{"name" "has_title" "description" "Title of node" "kind" "property" "validator" "non_empty"}
               {"name" "depends_on" "doc" "A depends on B" "kind" "object" "cardinality" "many_to_many"}])]
      (is (true? (:ok r1)))
      (is (= (get-in r1 [:data :text]) (get-in r2 [:data :text])))
      (is (= #{"cardinality" "validator"} (into #{} (map :key) (get-in r1 [:data :lost]))))
      (let [evaled (declare/read-project [{:file "kimun/rels.clj" :text (get-in r1 [:data :text])}])]
        (is (= #{"depends_on" "has_title"} (set (keys (:relations (first evaled))))))
        (is (= :object (get-in (first evaled) [:relations "depends_on" :kind]))))
      (is (false? (:ok (migrate/compile-relations :invalid))))))

  (testing "compile-rules emits declarative propositions and isolates imperative rules into :lost"
    (let [c1 (migrate/compile-rules
              [{"id" "r-imp" "python" "checks:verify" "handler" "fn"}
               {"id" "r-decl" "subject" "TaskDoc" "severity" "error" "moment" "on_save"
                "condition" "status != nil" "message" "Missing status" "callback" "py:notify"}])
          c2 (migrate/compile-rules
              {"r-decl" {:message "Missing status" :callback "py:notify" :condition "status != nil"
                         :moment :on_save :severity :error :subject "TaskDoc"}
               "r-imp" {:handler "fn" :python "checks:verify"}})]
      (is (true? (:ok c1)))
      (is (= (get-in c1 [:data :text]) (get-in c2 [:data :text])))
      (is (= #{:imperative-rule :imperative-rule-hook}
             (into #{} (map :what) (get-in c1 [:data :lost]))))
      (let [evaled (declare/read-project [{:file "kimun/rules.clj" :text (get-in c1 [:data :text])}])]
        (is (= 5 (count (:propositions (first evaled))))))
      (is (false? (:ok (migrate/compile-rules [123])))))))
