(ns kimun.typing.interface-test
  "Direct tests of the `typing` component sub-interfaces and modules (`D2`)."
  (:require [clojure.test :refer [deftest is]]
            [kimun.ports.interface.default :as host]
            [kimun.typing.interface.members :as members]
            [kimun.typing.interface.typing :as typing]
            [kimun.typing.members :as impl-members]))

(deftest isa-relations-and-empty-db-answers
  (is (= #{"isa" "rdf/type" "vocab.rdf/type"} impl-members/isa-relations))
  (let [db {:propositions []}]
    (is (= #{"UI.view"} (impl-members/concept-closure db "UI.view")))
    (is (= [] (members/members-under db "UI.view")))
    (is (= {} (typing/resolve-texts host/host db)))
    (let [r (typing/validate host/host db)]
      (is (true? (:ok? r)))
      (is (= 0 (:checked r)))
      (is (= [] (:results r))))))
