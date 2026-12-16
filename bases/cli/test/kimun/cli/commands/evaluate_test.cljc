(ns kimun.cli.commands.evaluate-test
  "The anchored evaluator's verbs over a temp project: symbols resolve by exact
   name, unique local name or declared title (ambiguous exit 2, missing exit 1 with
   suggestions), then related/rel/common reuse the graph traversals; the retired
   stubs name their replacement."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.cli.main :as main]
            [kimun.test-util :as ktu]))

(defn- run [dir & argv] (:envelope (main/run (vec argv) {"USER" "tester"} (str dir))))

(defn- project []
  (let [dir (ktu/temp-dir "kimun-eval-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p (:require [vocab.dcterms :as dcterms]))\n"
               "(relation uses \"A uses B.\")\n"
               "(uses gateway auth)\n(uses gateway cache)\n(uses worker cache)\n"
               "(dcterms/title gateway \"Puerta de entrada\")\n"
               "(isa ui.a Thing)\n(isa ui.b Thing)\n"))
    dir))

(deftest symbols-resolve-and-verbs-reuse-the-graph
  (let [dir (project)]
    (testing "related: by exact name"
      (let [e (run dir "related" "gateway")]
        (is (true? (:ok e)) (pr-str e))
        (is (= #{"auth" "cache"} (set (remove #(clojure.string/starts-with? % "lit:") (map :node (get-in e [:data :neighbors]))))))))
    (testing "a declared title resolves too"
      (is (= "gateway" (get-in (run dir "related" "Puerta de entrada") [:data :term]))))
    (testing "rel and common"
      (is (= ["p/uses"] (mapv :relation (get-in (run dir "rel" "gateway" "cache") [:data :relations]))))
      (is (= ["cache"] (get-in (run dir "common" "gateway" "worker") [:data :common]))))
    (testing "missing is exit 1 with suggestions; never guessed"
      (let [e (run dir "related" "gatewy")]
        (is (= 1 (:exit e)) (pr-str e))
        (is (= "eval/missing" (get-in e [:error :type])))))
    (testing "next on a term without a state machine is missing"
      (is (= 1 (:exit (run dir "next" "gateway")))))
    (testing "the retired stubs name their replacement"
      (doseq [v ["anchors" "derive"]]
        (let [e (run dir v)]
          (is (= 6 (:exit e)))
          (is (re-find #"was retired; use" (get-in e [:error :message]))))))))
