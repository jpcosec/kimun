(ns kimun.surface.core-test
  "The command line as data: the version comes from the resources, the first screen is short
   and by task, every group has its own help and every option is said somewhere."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.surface.interface :as surface]))

(deftest the-version-is-the-one-of-the-resources
  (is (= (str/trim (slurp (io/resource "VERSION"))) (:version (surface/version-data))))
  (is (= "sldb-v2" (:kernel (surface/version-data)))))

(deftest every-option-is-in-the-help
  (doseq [k (keys (merge surface/group-specs surface/global-specs))]
    (is (str/includes? surface/reference (str "--" (name k))) (str "--" (name k)))))

(defn- group-names
  "The groups the first screen lists."
  []
  (->> (str/split-lines surface/usage)
       (drop-while #(not (str/starts-with? % "groups")))
       rest
       (take-while (complement str/blank?))
       (mapcat #(str/split (str/trim (last (str/split % #": "))) #" +"))))

(deftest the-first-screen-is-short-and-says-how-to-ask-for-more
  (let [lines (str/split-lines surface/usage)]
    (is (<= (count lines) 45) "one screen")
    (doseq [more ["kimun help <group>" "kimun help forms [WORD]" "kimun help all"]]
      (is (some #(str/includes? % more) (take 10 lines)) more))
    (testing "the things one comes to do, each with the command or the form that does it"
      (doseq [named ["declare about --path" "kimun publications show PUB" "kimun publications diff FROM TO"
                     "declare about --proposition ID" "(certainty " "(anchors " "(q {" "(validate-shapes)"
                     "(export-rdf " "kimun sparql '" "stores changed --since HEAD" "`kimun languages`"]]
        (is (str/includes? surface/usage named) named)))
    (testing "and what does not exist yet, said where one would look for it"
      (let [not-yet (str/join "\n" (take-while (complement str/blank?) (drop-while #(not (str/starts-with? % "not yet")) lines)))]
        (doseq [missing ["without writing it" "one context only" "past publication"]]
          (is (str/includes? not-yet missing) missing))
        (testing "the battery of the languages exists: it is a task of the list, not something missing"
          (is (not (re-find #"battery|languages" not-yet)))
          (is (some #(re-find #"^  test the formal languages +`kimun languages`   the battery of tests of RDF, SKOS, SPARQL, SHACL, OWL RL" %) lines)))))))

(deftest every-group-has-a-help-of-its-own
  (let [groups (group-names)
        helps (map #(surface/help [%]) groups)]
    (is (< 30 (count groups)))
    (is (apply distinct? helps))
    (doseq [[group text] (map vector groups helps)]
      (testing group
        (is (str/starts-with? text (str "kimun " group " — ")))
        (is (str/includes? text (str "\n  " group)) "its commands")
        (is (= text (surface/help ["help" group])))
        (when-not (str/includes? text " — retired: ")
          (is (= 1 (count (re-seq #"(?m)^example: kimun |^no example that runs anywhere: " text)))
              "an example that runs, or why there is none"))))
    (testing "the options of a group come with what they mean"
      (is (str/includes? (surface/help ["sparql"]) "\n  --limit N "))
      (is (not (str/includes? (surface/help ["sparql"]) "--ranker"))))
    (testing "a group says what it does not do yet"
      (is (str/includes? (surface/help ["check"]) "not yet: --context chooses the shapes, not the facts"))
      (is (str/includes? (surface/help ["declare"]) "not yet: there is no way to try a statement without writing it"))
      (is (str/includes? (surface/help ["vocab"]) "are another command: `kimun languages`")))
    (testing "the battery of the languages says what it measures and what a row means"
      (let [text (surface/help ["languages"])]
        (doseq [said ["example: kimun languages" "passed | failed | cantTell | inapplicable | untested"
                      "RDF SKOS SPARQL SHACL \"OWL RL\" SCXML Prolog ELIZA Lisp SHRDLU"
                      "1 represents" "2 conserves" "3 runs alike" "DELEGATED" "(language-battery)"]]
          (is (str/includes? text said) said))))))

(deftest the-format-asked-for-is-read-from-a-line-that-does-not-parse
  (is (= "text" (surface/format-of ["nope" "--bogus" "--format" "text"])))
  (is (= "text" (surface/format-of ["nope" "--bogus" "--format=text"])))
  (is (= "json" (surface/format-of ["nope" "--format=xml"])))
  (is (= "json" (surface/format-of ["nope" "--format"])))
  (is (= "json" (surface/format-of ["nope" "--" "--format" "text"]))))
