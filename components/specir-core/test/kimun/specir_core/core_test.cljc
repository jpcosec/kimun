(ns kimun.specir-core.core-test
  "Tests for `kimun.specir-core.core` running inside the minimal `projects/core`
   closure (no `declare`, `pkg`, `rdf`, `views`, or Python)."
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [kimun.base.interface.schema :as schema]
            [kimun.base.test-util :refer [defspec]]
            [kimun.ports.interface.default :as default-host]
            [kimun.specir-core.interface :as specir]))

(def ^:private host default-host/host)

(deftest primitives-closed-vocabulary-test
  (is (= "specir.core" (:context specir/primitives)))
  (is (= 10 (count (:kinds specir/primitives))))
  (is (= 13 (count (:relations specir/primitives)))))

(deftest valid-kimun-brick-and-fs-edit-piece-test
  (let [d (specir/compile-spec
           host
           [{:op :datatype :name 'Text :doc "UTF-8 text"}
            {:op :datatype :name 'EditRequest :extends 'Text :doc "Guarded text edit"
             :fields [{:name 'old :type :string :doc "Exact target snippet"}
                      {:name 'new :type :string :doc "Replacement snippet"}]}
            {:op :datatype :name 'EditResult :doc "Atomic edit result"
             :fields [{:name 'written :type :boolean :doc "Whether written"}]}
            {:op :interface :name 'WorkspaceIO :doc "Confined workspace I/O"
             :ports [{:name 'edit :direction :in :type 'EditRequest :doc "Edit input"}
                     {:name 'result :direction :out :type 'EditResult :doc "Edit outcome"}]}
            {:op :brick :name 'workspace-io :implements 'WorkspaceIO
             :effects [:write :io]
             :constraints [[:map [:expected-hash :non-blank-string]]]
             :anchor "at:components/workspace-io/src/kimun/workspace_io/provider.cljc"
             :doc "Kimun workspace IO brick"
             :ports [{:name 'edit :direction :in :type 'EditRequest}
                     {:name 'result :direction :out :type 'EditResult}]}
            {:op :piece :name 'fs-edit :implements 'WorkspaceIO
             :effects [:write]
             :anchor "at:components/ops/src/kimun/ops/edit.cljc"
             :doc "Lego fs-edit piece"
             :ports [{:name 'edit :direction :in :type 'EditRequest}
                     {:name 'result :direction :out :type 'EditResult}]}
            {:op :class :name 'Consumer :doc "Downstream consumer"}
            {:op :effect :name 'AuditEffect :on 'fs-edit :doc "Writes activity record"}
            {:op :constraint :name 'SpanGuard :on 'fs-edit :expr "(<= span (* 2 lines))" :doc "Span bound"}
            {:op :anchor :name 'FsEditAnchor :on 'fs-edit :locator "at:ops/edit.cljc" :doc "Source anchor"}
            {:op :doc :entity 'Consumer :doc "Updated consumer doc"}
            {:op :brick :name 'sink :doc "Consumer brick"
             :ports [{:name 'in-res :direction :in :type 'EditResult}]}
            {:op :connect :from "fs-edit.result" :to "sink.in-res"}])
        chk (specir/check-spec d)]
    (is (true? (:ok? chk)) (pr-str chk))
    (is (empty? (:violations chk)))))

(deftest negative-type-direction-and-interface-checks-test
  (testing "incompatible out -> in port types"
    (let [d (specir/compile-spec
             host
             [{:op :datatype :name 'A :doc "Type A"}
              {:op :datatype :name 'B :doc "Type B"}
              {:op :brick :name 'p :doc "Producer"
               :ports [{:name 'out :direction :out :type 'A}]}
              {:op :brick :name 'c :doc "Consumer"
               :ports [{:name 'in :direction :in :type 'B}]}
              {:op :connect :from "p.out" :to "c.in"}])
          chk (specir/check-spec d)]
      (is (false? (:ok? chk)))
      (is (some #(= :specir/port-type-mismatch (:code %)) (:violations chk)))))

  (testing "wrong direction in -> out"
    (let [d (specir/compile-spec
             host
             [{:op :datatype :name 'A :doc "Type A"}
              {:op :brick :name 'p :doc "P" :ports [{:name 'x :direction :in :type 'A}]}
              {:op :brick :name 'c :doc "C" :ports [{:name 'y :direction :out :type 'A}]}
              {:op :connect :from "p.x" :to "c.y"}])
          chk (specir/check-spec d)]
      (is (false? (:ok? chk)))
      (is (= 2 (count (filter #(= :specir/port-direction-mismatch (:code %)) (:violations chk)))))))

  (testing "missing interface port"
    (let [d (specir/compile-spec
             host
             [{:op :datatype :name 'A :doc "Type A"}
              {:op :interface :name 'I :doc "Interface"
               :ports [{:name 'req :direction :in :type 'A}]}
              {:op :brick :name 'b :implements 'I :doc "Incomplete brick"}])
          chk (specir/check-spec d)]
      (is (false? (:ok? chk)))
      (is (some #(= :specir/missing-interface-port (:code %)) (:violations chk))))))

(defspec datatype-fields-valid-prop 30
  (prop/for-all [dt-name (gen/not-empty gen/string-alphanumeric)
                 field-name (gen/not-empty gen/string-alphanumeric)]
    (let [d (specir/compile-spec
             host
             [{:op :datatype :name (symbol dt-name) :doc "Generated type"
               :fields [{:name (symbol field-name) :type :string :doc "Generated field"}]}])]
      (and (:ok? (specir/check-spec d))
           (schema/valid? [:vector :map] (:propositions d))))))
