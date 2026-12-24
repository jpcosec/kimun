(ns kimun.name-resolution.gate-test
  "Unit tests for `kimun.name-resolution.gate/scan-canon-usage`: a canonical name
   (`title`, `subject`, ...) used as a local parameter or binding does not count
   as a use of `vocab.canon`; a free use still does."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.name-resolution.gate :as gate]))

(defn- uses? [text] (:uses-canon? (gate/scan-canon-usage text)))

(deftest local-bindings-are-not-canon-uses
  (testing "function parameters, destructuring and let/for bindings"
    (is (false? (uses? "(defn f [title subject] (str title subject))")))
    (is (false? (uses? "(defn- f [{:keys [title]}] title)")))
    (is (false? (uses? "(fn [{:strs [label] :as comment}] [label comment])")))
    (is (false? (uses? "(let [title 1 [subject & more] [2 3]] (+ title subject))")))
    (is (false? (uses? "(for [creator [1 2] :let [label (inc creator)] :when label] label)")))
    (is (false? (uses? "(if-let [title (first [1])] title nil)")))
    (is (false? (uses? "(letfn [(title [x] x)] (title 1))")))
    (is (false? (uses? "(as-> 1 subject (inc subject))"))))
  (testing "a free canonical name is still a use"
    (is (true? (uses? "(title doc \"Kimun\")")))
    (is (true? (uses? "(defn f [x] (subject x))")))
    (is (true? (uses? "(let [x title] x)")))
    (is (true? (uses? "(if-let [x 1] x title)"))
        "the else branch does not see the if-let binding")
    (is (true? (uses? "(defn f [{:keys [x] :or {x title}}] x)"))
        "an :or default is evaluated outside the binding"))
  (testing "a local def shadows the canonical name"
    (is (false? (uses? "(defn title [x] x) (title 1)")))
    (is (false? (uses? "(defn- subject [x] x) (subject 1)")))))
