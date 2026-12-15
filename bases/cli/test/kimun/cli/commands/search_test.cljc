(ns kimun.cli.commands.search-test
  "The `kimun search` group (K6): ranked lexical search over the graph's
   terms through the live session (`(search-terms …)`), hits as
   {:id :title :score :tags}; a missing query is a usage error (exit 6)."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.cli.main :as main]
            [kimun.test-util :as ktu]))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(defn- project []
  (let [dir (ktu/temp-dir "kimun-search-cli-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p)\n"
               "(relation knows \"d\")\n"
               "(knows store/datalevin store/compact)\n"
               "(knows ui/dashboard ui/view)\n"))
    dir))

(deftest search-ranks-graph-terms
  (let [dir (project)
        e (run-cli dir "search" "datalevin" "compact")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "search" (:command e)))
    (let [hits (get-in e [:data :hits])]
      (is (seq hits))
      (doseq [h hits]
        (is (contains? h :id))
        (is (contains? h :title))
        (is (contains? h :score))
        (is (contains? h :tags)))
      (is (some #(str/includes? (str (:id %)) "datalevin") hits)
          "the datalevin term is found without guessing its exact id"))))

(deftest search-without-query-is-a-usage-error
  (let [e (run-cli (project) "search")]
    (is (= 6 (:exit e)) (pr-str e))
    (is (= :cli/usage (keyword (get-in e [:error :type]))))))
