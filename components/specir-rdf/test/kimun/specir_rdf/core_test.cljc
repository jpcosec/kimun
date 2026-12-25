(ns kimun.specir-rdf.core-test
  "Mandatory `:lost []` projection gate and pySHACL conformance tests for
   `kimun.specir-rdf.core` (T6)."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.kernel.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as default-host]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.specir-rdf.interface :as proj]
            [kimun.specir-rdf.core :as core]
            [kimun.specir-core.interface :as specir]))

(def ^:private host default-host/host)

(deftest every-specir-primitive-projects-with-zero-loss-test
  (is (= [] (core/uncovered-primitives))
      "every primitive kind and relation in specir.core must have an RDF rule")
  (let [d (specir/compile-spec
           host
           [{:op :class :name 'Thing :doc "Base class"}
            {:op :datatype :name 'Payload :doc "Sample payload"
             :fields [{:name 'id :type :string :doc "Identifier"}]}
            {:op :interface :name 'Runner :doc "Runner iface"
             :ports [{:name 'in :direction :in :type 'Payload :doc "Input"}]}
            {:op :brick :name 'worker :implements 'Runner :doc "Worker brick"
             :effects [:pure]
             :constraints ["non-empty"]
             :anchor "at:worker.clj"
             :ports [{:name 'in :direction :in :type 'Payload :doc "Input"}
                     {:name 'out :direction :out :type 'Payload :doc "Output"}]}
            {:op :piece :name 'step :doc "Atomic step"}
            {:op :effect :name 'ReadEff :on 'step :doc "Read effect"}
            {:op :constraint :name 'C1 :on 'step :expr "(pos? x)" :doc "Positive"}
            {:op :anchor :name 'A1 :on 'step :locator "at:step.clj" :doc "Locator"}
            {:op :connect :from "worker.out" :to "worker.in"}])
        out (core/project-specir d)]
    (is (= [] (:lost out)) (pr-str (:lost out)))
    (is (pos? (get-in out [:data :triples])))
    (is (nil? (:empty-reason out)))))

(deftest empty-specir-db-reports-empty-reason-test
  (let [out (core/project-specir (db/empty-db))]
    (is (= [] (:lost out)))
    (is (some? (:empty-reason out)))
    (is (= 0 (get-in out [:data :triples])))))

(deftest pyshacl-validates-specir-rdf-test
  (let [semantic-ok? (try
                       (boolean (semantic/python-path))
                       (catch Throwable _ false))]
    (if-not semantic-ok?
      (println "SKIP pyshacl-validates-specir-rdf-test: semantic adapter unavailable")
      (do
        (testing "valid specir.core brick conforms to SHACL"
          (let [d (specir/compile-spec
                   host
                   [{:op :datatype :name 'Doc :doc "Document"}
                    {:op :brick :name 'reader :doc "Reads docs"
                     :ports [{:name 'in :direction :in :type 'Doc :doc "Doc input"}]}])
                res (proj/validate-specir-rdf d)]
            (is (true? (:conforms res)) (pr-str res))
            (is (= [] (:lost res)))))

        (testing "malformed brick without doc triggers SHACL sh:Violation"
          (let [d (specir/compile-spec
                   host
                   [{:op :brick :name 'undocumented}])
                res (proj/validate-specir-rdf d)]
            (is (false? (:conforms res)) (pr-str res))
            (is (seq (:results res)))))))))
