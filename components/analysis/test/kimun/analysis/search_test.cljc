(ns kimun.analysis.search-test
  "Unit and SDK integration tests for `kimun.lib.analysis.search` (`sections-find`,
   `repo-text-search`, and graph-boosted `corpus-rank`)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.analysis.search :as search]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.search.interface.sdk :as search-sdk]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [search-sdk/group] []))

(def ^:private sample-docs
  [{:path "docs/alpha.md"
    :text "# Architecture Overview\n\n```md\n# Fake Fenced Heading\n```\n\n## Datalevin Compact Engine\n\nDirect datoms and three KV DBIs.\n"}
   {:path "docs/beta.md"
    :text "# Operations\n\n## Backup and Recovery\n\nSteps to recover data.mdb safely.\n"}
   {:path "docs/gamma.md"
    :text "# Notes\n\nRelated to alpha storage design.\n"}])

(deftest sections-find-and-repo-text-search-test
  (testing "sections-find ignores fenced headings and scores nested section paths deterministically"
    (let [res (search/sections-find sample-docs "Datalevin Compact Engine")]
      (is (= 1 (count res)))
      (is (= "docs/alpha.md" (:path (first res))))
      (is (= ["Architecture Overview" "Datalevin Compact Engine"] (:section-path (first res))))
      (is (empty? (search/sections-find sample-docs "Fake Fenced Heading")))))

  (testing "repo-text-search supports literal, case-insensitive, and regex matching"
    (let [lit (search/repo-text-search sample-docs "data.mdb")
          rx (search/repo-text-search sample-docs "KV\\s+DBIs" {:regex? true})]
      (is (= 1 (count lit)))
      (is (= {:path "docs/beta.md" :line 5 :score 1}
             (select-keys (first lit) [:path :line :score])))
      (is (= 1 (count rx)))
      (is (= "docs/alpha.md" (:path (first rx)))))))

(deftest corpus-rank-bm25-and-graph-boost-test
  (let [plain (search/corpus-rank sample-docs "datalevin datoms")
        boosted (search/corpus-rank sample-docs "datalevin datoms"
                                    {:graph-neighbors {"docs/gamma.md" #{"docs/alpha.md"}}
                                     :graph-boost 0.5})]
    (is (= ["docs/alpha.md"] (mapv :path plain)))
    (is (= "docs/alpha.md" (:path (first boosted))))
    (is (= #{"docs/alpha.md" "docs/gamma.md"} (set (map :path boosted))))
    (is (pos? (:graph-boost (second boosted))))))

(deftest sdk-eval-search-integration-test
  (let [dir (ktu/temp-dir "kimun-sdk-search-")]
    (try
      (fs/create-dirs (fs/path dir "kimun"))
      (fs/create-dirs (fs/path dir "docs"))
      (spit (str (fs/path dir "docs" "guide.md")) "# Guide\n\n## Compact Layout\n\nLMDB pages compacted.\n")
      (spit (str (fs/path dir "docs" "ref.md")) "# Reference\n\nSee guide details.\n")
      (spit (str (fs/path dir "kimun" "links.clj"))
            "(ns demo.links)\n(relation cites \"Cites\" {:kind :object})\n(cites (at \"docs/ref.md\") (at \"docs/guide.md\"))\n")
      (let [{:keys [session]} (project-session/open-project-session dir {:sdk test-sdk :memory true :read-only true})]
        (try
          (let [secs (:value (session/eval! session "(sections-find \"Compact Layout\")"))
                hits (:value (session/eval! session "(text-search \"LMDB\")"))
                ranked (:value (session/eval! session "(corpus-rank \"LMDB compacted\")"))]
            (is (= "docs/guide.md" (:path (first secs))))
            (is (= "docs/guide.md" (:path (first hits))))
            (is (= "docs/guide.md" (:path (first ranked))))
            (is (= #{"docs/guide.md" "docs/ref.md"} (set (map :path ranked)))))
          (finally
            (session/close! session))))
      (finally
        (fs/delete-tree dir)))))
