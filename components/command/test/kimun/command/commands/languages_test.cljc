(ns kimun.command.commands.languages-test
  "Direct tests of `kimun.command.commands.languages`: the whole battery, the languages
   named in any case, and the language the battery does not have."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.languages :as languages]))

(deftest the-languages-named-are-the-ones-run
  (testing "one language that runs no case: its three rows, untested, and the text"
    (let [e (languages/dispatch "prolog" [] {} {:cwd "."})]
      (is (true? (:ok e)))
      (is (= "languages" (:command e)))
      (is (= [["Prolog" 1 "untested"] ["Prolog" 2 "untested"] ["Prolog" 3 "untested"]]
             (map (juxt :language :level :result) (get-in e [:data :rows]))))
      (is (str/starts-with? (get-in e [:data :report]) "kimun languages — the battery of formal languages"))
      (is (str/includes? (get-in e [:data :report]) "summary: 0 passed · 0 failed · 0 cantTell · 0 inapplicable · 3 untested (of 3 rows)"))))
  (testing "several, by their first word or without their spaces"
    (doseq [[argv want] [[["owl" "LISP"] ["OWL RL" "Lisp"]] [["owlrl"] ["OWL RL"]] [["OWL RL" "eliza"] ["OWL RL" "ELIZA"]]]]
      (is (= want (distinct (map :language (get-in (languages/dispatch (first argv) (rest argv) {} {:cwd "."}) [:data :rows]))))
          (pr-str argv))))
  (testing "a language the battery does not have is a usage error that lists the ten"
    (let [e (languages/dispatch "cobol" [] {} {:cwd "."})]
      (is (false? (:ok e)))
      (is (= 6 (:exit e)))
      (is (= "cli/usage" (get-in e [:error :type])))
      (is (= ["RDF" "SKOS" "SPARQL" "SHACL" "OWL RL" "SCXML" "Prolog" "ELIZA" "Lisp" "SHRDLU"]
             (get-in e [:error :data :known]))))))
