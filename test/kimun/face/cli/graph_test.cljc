(ns kimun.face.cli.graph-test
  "`kimun graph data` and `kimun graph cycles` (decision: the node/link graph
   `GET /api/graph` serves, now reachable from the CLI)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.test-util :as ktu]))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(defn- project
  "A project whose `kimun/` declares three propositions: two share `knows`, and
   `isa` closes a cycle (a -> b -> a)."
  []
  (let [dir (ktu/temp-dir "kimun-graph-cli-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p)\n"
               "(relation isa \"d\")\n"
               "(relation knows \"d\")\n"
               "(isa a b)\n"
               "(isa b a)\n"
               "(knows a c)\n"))
    dir))

(deftest graph-data-is-the-propositions-node-link
  (let [dir (project)
        e (run-cli dir "graph" "data" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "graph data" (:command e)))
    (is (nil? (:store e)))
    (let [{:keys [nodes edges stats]} (:data e)]
      (is (= 3 (:nodes stats)) "a, b and c")
      (is (= 3 (:edges stats)))
      (is (every? #(and (contains? % :id) (contains? % :kind)) nodes))
      (is (every? #(and (contains? % :id) (contains? % :source) (contains? % :target)
                        (contains? % :relation))
                  edges))
      (is (= #{"p/isa" "p/knows"} (set (map :relation edges)))))))

(deftest graph-data-filters-by-relation-and-kind-with-a-limit
  (let [dir (project)]
    (testing "--relation keeps only that relation, as its context writes it"
      (let [e (run-cli dir "graph" "data" "--relation" "p/knows" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["p/knows"] (mapv :relation (get-in e [:data :edges]))))
        (is (= 2 (get-in e [:data :stats :returned-nodes]))))
      (testing "the bare name does not match: the context qualifies it"
        (let [e (run-cli dir "graph" "data" "--relation" "knows" "--format" "json")]
          (is (= [] (get-in e [:data :edges]))))))
    (testing "--kind keeps only the edges that touch that node kind"
      (let [e (run-cli dir "graph" "data" "--kind" "term" "--limit" "1" "--format" "json")]
        (is (true? (:ok e)) (pr-str e))
        (is (= 1 (get-in e [:data :stats :returned-edges])))))
    (testing "an invalid --limit is cli/usage with exit 6"
      (let [e (run-cli dir "graph" "data" "--limit" "0" "--format" "json")]
        (is (false? (:ok e)))
        (is (= "cli/usage" (get-in e [:error :type])))
        (is (= 6 (:exit e)))))))

(deftest graph-cycles-finds-the-declared-cycle
  (let [dir (project)
        e (run-cli dir "graph" "cycles" "--format" "json")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "graph cycles" (:command e)))
    (is (= [["a" "b"]] (:data e)) "the isa cycle a -> b -> a is reported as its node path"))
  (testing "the subcommand list is declared"
    (let [e (run-cli (project) "graph" "nope" "--format" "json")]
      (is (= "cli/usage" (get-in e [:error :type])))
      (is (= ["cycles" "data"] (get-in e [:error :data :known]))))))
