(ns kimun.query.datalog-datalevin-equiv-test
  "Differential equivalence tests (`T11`, `D7`) between the frozen in-memory
   `datalog-q` subset and the live Datalevin (`1.2.11`) pod, plus Ring 2
   `DerivedEngine` wipe/rebuild verification."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.pkg.interface.contracts :as contracts]
            [kimun.ports.interface.datalevin :as datalevin]
            [kimun.ports.interface.default :as default-host]
            [kimun.query.interface.datalog :as datalog]))

(def ^:private host default-host/host)

(defn- sample-db []
  (db/transact
   (db/empty-db)
   host
   [{:op :def-relation :relation "demo/depends" :doc "Dependency edge" :context "demo"}
    {:op :def-relation :relation "demo/status" :doc "Node status" :context "demo"}
    {:op :assert :r "demo/depends" :a 'A :b 'B :context "demo" :how :declared :by "jp"}
    {:op :assert :r "demo/depends" :a 'B :b 'C :context "demo" :how :declared :by "jp"}
    {:op :assert :r "demo/status" :a 'A :b "active" :context "demo" :how :observed :by "reader"}
    {:op :assert :r "demo/status" :a 'C :b "done" :context "demo" :how :declared :by "jp"}]))

(deftest frozen-subset-metadata-test
  (is (= :datalevin (:backend-of-record datalog/supported-in-memory-subset)))
  (is (contains? (:proposition-attrs datalog/supported-in-memory-subset) :prop/r)))

(deftest differential-equivalence-in-memory-vs-datalevin-test
  (if-not (datalevin/available?)
    (println "SKIP differential-equivalence-in-memory-vs-datalevin-test: datalevin pod unavailable")
    (let [d (sample-db)
          conn (datalevin/open-conn nil datalog/kimun-schema)]
      (try
        (datalevin/transact! conn (datalog/db->tx-data d))
        (doseq [[label q]
                [["all proposition relations"
                  '[:find ?r :where [?e :prop/r ?r]]]
                 ["propositions by relation"
                  '[:find ?id :where [?e :prop/r "demo/depends"] [?e :entity/id ?id]]]
                 ["propositions by context"
                  '[:find ?r :where [?e :prop/context "demo"] [?e :prop/r ?r]]]
                 ["propositions by provenance :how"
                  '[:find ?r :where [?e :prop/how :observed] [?e :prop/r ?r]]]
                 ["propositions by author :by"
                  '[:find ?r :where [?e :prop/by "jp"] [?e :prop/r ?r]]]]]
          (testing label
            (let [mem-res (set (datalog/datalog-q d q))
                  dlv-res (set (datalevin/q q conn))]
              (is (= mem-res dlv-res) (str "mismatch for " label)))))
        (finally
          (datalevin/close-conn conn))))))

(deftest datalevin-derived-engine-wipe-rebuild-test
  (if-not (datalevin/available?)
    (println "SKIP datalevin-derived-engine-wipe-rebuild-test: datalevin pod unavailable")
    (let [d (sample-db)
          eng (contracts/make-datalevin-engine)
          q '[:find ?r :where [?e :prop/r ?r]]
          ver (contracts/verify-ring2-engine eng d q)]
      (is (true? (:ok ver)) (pr-str ver))
      (is (true? (get-in ver [:checks :rebuilt-equal])))
      (is (true? (get-in ver [:checks :verified])))
      ;; clean up ephemeral store
      (contracts/verify eng d))))
