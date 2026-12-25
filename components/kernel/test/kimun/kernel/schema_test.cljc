(ns kimun.kernel.schema-test
  "Unit and generative property tests for `kimun.kernel.schema` (D8)."
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.test.check.generators :as gen]
            [clojure.test.check.properties :as prop]
            [kimun.kernel.interface.schema :as schema]
            [kimun.kernel.schema :as impl]
            [kimun.kernel.test-util :refer [defspec]]))

(deftest primitives-test
  (testing "basic primitive schemas"
    (is (schema/valid? :any {:a 1}))
    (is (schema/valid? :nil nil))
    (is (not (schema/valid? :nil false)))
    (is (schema/valid? :string ""))
    (is (not (schema/valid? :non-blank-string "   ")))
    (is (schema/valid? :non-blank-string "ok"))
    (is (schema/valid? :keyword :foo/bar))
    (is (schema/valid? :symbol 'foo/bar))
    (is (schema/valid? :boolean false))
    (is (schema/valid? :int 42))
    (is (not (schema/valid? :int 3.14)))
    (is (schema/valid? :number 3.14))
    (is (not (schema/valid? :number Double/NaN)))))

(deftest compound-and-closed-map-test
  (let [s [:map {:closed? true :doc "A capability"}
           [:name {:doc "Capability name"} :non-blank-string]
           [:effect [:enum :pure :read :write]]
           [:tags {:optional? true} [:vector :keyword]]
           [:meta {:optional? true} [:maybe [:map-of :keyword :any]]]
           [:range {:optional? true} [:tuple :int :int]]
           [:flags {:optional? true} [:set :keyword]]
           [:id {:optional? true} [:or :int :string]]]]
    (is (schema/valid? s {:name "grep" :effect :read}))
    (is (schema/valid? s {:name "grep" :effect :read :tags [:search] :meta nil :range [1 5] :flags #{:ro} :id "g1"}))
    (let [bad (impl/validate s {:name "" :effect :boom :extra 123})]
      (is (false? (:ok? bad)))
      (is (= #{[:name] [:effect] [:extra]} (set (map :path (:errors bad))))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"schema validation failed"
                          (schema/assert-valid! s {:effect :read})))))

(deftest json-schema-projection-test
  (let [s [:map {:closed? true :doc "Read args"}
           [:path {:doc "Relative path"} :non-blank-string]
           [:limit {:optional? true} :int]
           [:mode {:optional? true} [:enum :fast :exact]]
           [:files {:optional? true} [:vector :string]]]
        js (schema/schema->json-schema s)]
    (is (= "object" (:type js)))
    (is (false? (:additionalProperties js)))
    (is (= "Read args" (:description js)))
    (is (= ["path"] (:required js)))
    (is (= {:type "string" :minLength 1 :description "Relative path"}
           (get-in js [:properties "path"])))
    (is (= {:type "integer"} (get-in js [:properties "limit"])))
    (is (= {:enum ["fast" "exact"]} (get-in js [:properties "mode"])))
    (is (= {:type "array" :items {:type "string"}} (get-in js [:properties "files"])))))

(defspec valid-int-vector-prop 50
  (prop/for-all [xs (gen/vector gen/small-integer 0 10)]
    (schema/valid? [:vector :int] xs)))

(defspec valid-closed-record-prop 50
  (prop/for-all [name-s (gen/not-empty gen/string-alphanumeric)
                 n gen/small-integer
                 eff (gen/elements [:pure :read :write])]
    (let [s [:map {:closed? true}
             [:name :non-blank-string]
             [:count :int]
             [:effect [:enum :pure :read :write]]]]
      (schema/valid? s {:name name-s :count n :effect eff}))))
