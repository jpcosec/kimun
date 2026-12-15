(ns kimun.scxml.interface-test
  "Direct tests of the `scxml` component interface: constants and pure functions
   re-exported from `kimun.scxml.machine`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.scxml.interface :as scxml]))

(deftest constants-name-the-scxml-vocabulary-and-shacl-bindings
  (is (= "http://www.w3.org/2005/07/scxml#" scxml/scxml-iri))
  (is (= "retract" scxml/retract-event))
  (is (= #{"datalog"} scxml/datamodels))
  (is (= "vocab.sh/targetClass" scxml/target-class-relation))
  (is (= "vocab.sh/path" scxml/path-relation)))

(deftest pure-evaluator-entry-points-answer-on-an-empty-db
  (let [db {:propositions []}]
    (is (= [] (scxml/standing db)))
    (is (= [] (scxml/machine-ids db)))
    (is (nil? (scxml/machine db "m")))
    (is (= [] (scxml/machines db)))
    (is (= [] (scxml/check-changes db)))))
