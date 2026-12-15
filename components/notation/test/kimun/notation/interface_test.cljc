(ns kimun.notation.interface-test
  "Direct tests of the `notation` component interface: builtin catalog, template
   rendering and spec id/YAML helpers."
  (:require [clojure.test :refer [deftest is]]
            [kimun.notation.interface :as notation]))

(deftest builtin-catalog-and-defaults
  (is (seq notation/builtin-ids))
  (is (= "*" notation/any-relation))
  (is (contains? notation/fragment-kinds "alt"))
  (is (some? (notation/builtin "component")))
  (is (= "hierarchy" (notation/default-id {:hierarchy "Machine"})))
  (is (= "component" (notation/default-id {})))
  (is (= "Hello Ada" (notation/render-template "Hello {name}" {:name "Ada"})))
  (is (true? (notation/where-matches? "has(x)" {:x 1})))
  (is (false? (notation/where-matches? "x = \"a\"" {:x "b"}))))

(deftest spec-export-helpers
  (is (= "state" (notation/spec-type "statechart")))
  (is (= "kimun-view" (notation/spec-id "")))
  (is (= {"a" "a" "1x" "_1x" "a-b" "a_b"}
         (notation/node-ids ["a" "1x" "a-b"])))
  (is (= "1" notation/spec-version))
  (is (= "\"a\": 1\n" (notation/->yaml {"a" 1})))
  (is (= {:id "x" :type "state" :nodes #{} :edges #{}}
         (notation/read-spec "id: x\ntype: state\ndata:\n  states: []\n  transitions: []\n"))))
