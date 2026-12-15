(ns kimun.typing.interface-test
  "Direct tests of the `typing` component interface: membership closure and the
   validation envelope on an empty db."
  (:require [clojure.test :refer [deftest is]]
            [kimun.ports.interface.default :as host]
            [kimun.typing.interface :as typing]))

(deftest isa-relations-and-empty-db-answers
  (is (= #{"isa" "rdf/type" "vocab.rdf/type"} typing/isa-relations))
  (let [db {:propositions []}]
    (is (= #{"UI.view"} (typing/concept-closure db "UI.view")))
    (is (= [] (typing/members-under db "UI.view")))
    (is (= {} (typing/resolve-texts host/host db)))
    (let [r (typing/validate host/host db)]
      (is (true? (:ok? r)))
      (is (= 0 (:checked r)))
      (is (= [] (:results r))))))
