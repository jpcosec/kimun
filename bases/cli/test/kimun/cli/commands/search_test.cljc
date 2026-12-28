(ns kimun.cli.commands.search-test
  "The `kimun search` group (K6): ranked lexical search over the graph's
   terms through the live session (`(search-terms …)`), hits as
   {:id :title :score :tags}; a missing query is a usage error (exit 6)."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.embeddings.interface :as embeddings]
            [kimun.service.in-process :as main]
            [kimun.http.core :as http]
            [kimun.http.routes :as routes]
            [kimun.mcp.mcp :as mcp]
            [kimun.test-util.interface :as ktu]))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(defn- project []
  (let [dir (ktu/temp-dir "kimun-search-cli-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p)\n"
               "(relation knows \"d\")\n"
               "(knows store/lmdbstore store/compact)\n"
               "(knows ui/dashboard ui/view)\n"))
    dir))

(deftest search-ranks-graph-terms
  (let [dir (project)
        e (run-cli dir "search" "lmdbstore" "compact")]
    (is (true? (:ok e)) (pr-str e))
    (is (= "search" (:command e)))
    (let [hits (get-in e [:data :hits])]
      (is (seq hits))
      (doseq [h hits]
        (is (contains? h :id))
        (is (contains? h :title))
        (is (contains? h :score))
        (is (contains? h :tags)))
      (is (some #(str/includes? (str (:id %)) "lmdbstore") hits)
          "the lmdbstore term is found without guessing its exact id"))))

(deftest search-says-how-many-embeddings-are-missing
  (with-redefs [embeddings/scorer (fn [_] (fn [_ texts] {:pending (count texts)}))]
    (let [e (run-cli (project) "search" "lmdbstore")]
      (is (true? (:ok e)) (pr-str e))
      (is (= ["bm25"] (distinct (map :ranker (get-in e [:data :hits])))))
      (is (some #(str/includes? % "embeddings are still being computed") (:warnings e)) (pr-str e)))))

(deftest http-and-mcp-search-are-the-same-answer
  (let [dir (project)
        h (http/handler routes/routes {:cwd (str dir) :env {} :sdk 'kimun.service.sdk/fns})
        r (h {:request-method :get :uri "/api/search"
              :headers {"host" "127.0.0.1"}
              :query-string "q=lmdbstore%20compact&k=2"})
        body (json/parse-string (:body r) true)
        mcp-res (json/parse-string
                 (mcp/handle-line
                  (json/generate-string
                   {"jsonrpc" "2.0" "id" 1 "method" "tools/call"
                    "params" {"name" "kimun_search"
                              "arguments" {"query" "lmdbstore compact" "k" 2}}})
                  {:env {} :cwd (str dir) :version "test" :sdk 'kimun.service.sdk/fns}))]
    (is (= 200 (:status r)) (str (:body r)))
    (is (seq (get-in body [:data :hits])))
    (is (false? (get-in mcp-res ["result" "isError"])) (pr-str mcp-res))
    (let [env (json/parse-string (get-in mcp-res ["result" "content" 0 "text"]) true)]
      (is (= (mapv :id (get-in body [:data :hits]))
             (mapv :id (get-in env [:data :hits])))
          "HTTP and MCP answer the same hits"))
  (testing "no q is a missing-parameter failure"
    (let [h (http/handler routes/routes {:cwd (str dir) :env {} :sdk 'kimun.service.sdk/fns})
          r (h {:request-method :get :uri "/api/search" :headers {"host" "127.0.0.1"}})]
      (is (not= 200 (:status r)))))))

(deftest search-eval-reads-a-yaml-question-set
  (let [dir (project)]
    (spit (str (fs/path dir "qs.yaml"))
          (str "questions:\n"
               "  - id: q1\n    question: \"lmdbstore compact\"\n    expected_atom_ids: [store/lmdbstore]\n"
               "  - id: out\n    question: \"unrelated\"\n    expected_atom_ids: []\n"))
    (let [e (run-cli dir "search" "--eval" "qs.yaml" "--k" "3")]
      (is (true? (:ok e)) (pr-str e))
      (is (= "search eval" (:command e)))
      (is (= 1 (get-in e [:data :aggregate :n])))
      (is (= 1.0 (get-in e [:data :aggregate :hit-at-k])))
      (is (= ["out"] (mapv :id (get-in e [:data :out-of-coverage])))))))

(deftest search-without-query-is-a-usage-error
  (let [e (run-cli (project) "search")]
    (is (= 6 (:exit e)) (pr-str e))
    (is (= :cli/usage (keyword (get-in e [:error :type]))))))
