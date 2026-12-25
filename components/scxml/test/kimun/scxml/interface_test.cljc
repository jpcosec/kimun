(ns kimun.scxml.interface-test
  "Direct tests of the `scxml` component interface: constants and pure functions
   re-exported from `kimun.scxml.machine`."
  (:require [clojure.test :refer [deftest is]]
            [kimun.scxml.interface :as scxml]
            [kimun.scxml.machine :as machine]))

(deftest constants-name-the-scxml-vocabulary-and-shacl-bindings
  (is (= "http://www.w3.org/2005/07/scxml#" machine/scxml-iri))
  (is (= "retract" machine/retract-event))
  (is (= #{"datalog"} machine/datamodels))
  (is (= "vocab.sh/targetClass" machine/target-class-relation))
  (is (= "vocab.sh/path" machine/path-relation)))

(deftest pure-evaluator-entry-points-answer-on-an-empty-db
  (let [db {:propositions []}]
    (is (= [] (scxml/standing db)))
    (is (= [] (scxml/machine-ids db)))
    (is (nil? (machine/machine db "m")))
    (is (= [] (scxml/machines db)))
    (is (= [] (scxml/check-changes db)))))
