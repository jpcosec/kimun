(ns kimun.graph.odrl-test
  "Acceptance policies as ODRL (decision 35 onto the shipped vocab.odrl,
   2026-12-15): a policy declared as propositions decides :accept/:propose/
   :discard for an author; a prohibition wins; no rule is :propose; the plain
   keywords export to their ODRL equivalents."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.graph.odrl :as odrl]))

(defn- t [s] {:term s})
(defn- p [r a b] {:r r :a (t a) :b (t b)})

(def ^:private db
  {:propositions
   [(p "vocab.rdf/type" "pol" "vocab.odrl/Policy")
    ;; jev may modify, but needs consent
    (p "vocab.odrl/permission" "pol" "r-jev")
    (p "vocab.odrl/action" "r-jev" "vocab.odrl/modify")
    (p "vocab.odrl/assignee" "r-jev" "jev 0.3")
    (p "vocab.odrl/duty" "r-jev" "d-jev")
    (p "vocab.odrl/action" "d-jev" "vocab.odrl/obtainConsent")
    ;; ana may modify freely
    (p "vocab.odrl/permission" "pol" "r-ana")
    (p "vocab.odrl/action" "r-ana" "vocab.odrl/modify")
    (p "vocab.odrl/assignee" "r-ana" "ana")
    ;; spam-bot may not
    (p "vocab.odrl/prohibition" "pol" "r-bot")
    (p "vocab.odrl/action" "r-bot" "vocab.odrl/modify")
    (p "vocab.odrl/assignee" "r-bot" "spam-bot")]})

(deftest a-declared-policy-decides-per-author
  (is (= :accept (:decision (odrl/decision db "pol" "ana"))))
  (is (= :propose (:decision (odrl/decision db "pol" "jev 0.3"))) "permission with an obtainConsent duty")
  (is (= :discard (:decision (odrl/decision db "pol" "spam-bot"))))
  (testing "no applicable rule is :propose (nothing enters without a rule)"
    (is (= :propose (:decision (odrl/decision db "pol" "stranger"))))
    (is (= :propose (:decision (odrl/decision db "pol" nil)))))
  (testing "a prohibition wins over a permission for the same author"
    (let [db2 (update db :propositions conj
                      (p "vocab.odrl/prohibition" "pol" "r-ana-no")
                      (p "vocab.odrl/action" "r-ana-no" "vocab.odrl/modify")
                      (p "vocab.odrl/assignee" "r-ana-no" "ana"))]
      (is (= :discard (:decision (odrl/decision db2 "pol" "ana"))))))
  (testing "a rule without assignee applies to everyone"
    (let [db3 {:propositions [(p "vocab.odrl/permission" "open" "r")
                              (p "vocab.odrl/action" "r" "vocab.odrl/modify")]}]
      (is (= :accept (:decision (odrl/decision db3 "open" nil)))))))

(deftest keywords-export-to-their-odrl-equivalents
  (is (some #(= ["P" "vocab.odrl/prohibition" "R"] %) (odrl/keyword-policy :discard "P" "R" "D")))
  (is (some #(= ["R" "vocab.odrl/action" "vocab.odrl/modify"] %) (odrl/keyword-policy :accept "P" "R" "D")))
  (is (some #(= ["D" "vocab.odrl/action" "vocab.odrl/obtainConsent"] %) (odrl/keyword-policy :propose "P" "R" "D")))
  (testing "each keyword round-trips through decision"
    (doseq [k [:accept :propose :discard]]
      (let [db {:propositions (mapv (fn [[s pr o]] (p pr s o)) (odrl/keyword-policy k "P" "R" "D"))}]
        (is (= k (:decision (odrl/decision db "P" nil))) (str k))))))
