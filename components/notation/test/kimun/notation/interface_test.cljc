(ns kimun.notation.interface-test
  "Direct tests of the `notation` component sub-interfaces and modules (`D2`)."
  (:require [clojure.test :refer [deftest is]]
            [kimun.notation.interface.notation :as notation]
            [kimun.notation.interface.spec-read :as spec-read]
            [kimun.notation.notation :as impl-notation]
            [kimun.notation.spec-export :as spec-export]))

(deftest builtin-catalog-and-defaults
  (is (seq impl-notation/builtin-ids))
  (is (= "*" impl-notation/any-relation))
  (is (contains? impl-notation/fragment-kinds "alt"))
  (is (some? (impl-notation/builtin "component")))
  (is (= "hierarchy" (notation/default-id {:hierarchy "Machine"})))
  (is (= "component" (notation/default-id {})))
  (is (= "Hello Ada" (impl-notation/render-template "Hello {name}" {:name "Ada"})))
  (is (true? (impl-notation/where-matches? "has(x)" {:x 1})))
  (is (false? (impl-notation/where-matches? "x = \"a\"" {:x "b"}))))

(deftest spec-export-helpers
  (is (= "state" (spec-export/spec-type "statechart")))
  (is (= "kimun-view" (spec-export/spec-id "")))
  (is (= {"a" "a" "1x" "_1x" "a-b" "a_b"}
         (spec-export/node-ids ["a" "1x" "a-b"])))
  (is (= "1" spec-export/spec-version))
  (is (= "\"a\": 1\n" (spec-export/->yaml {"a" 1})))
  (is (= {:id "x" :type "state" :nodes #{} :edges #{}}
         (spec-read/read-spec "id: x\ntype: state\ndata:\n  states: []\n  transitions: []\n"))))
