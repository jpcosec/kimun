(ns kimun.ops.search-terms-test
  "K6: ranked lexical search over graph terms (`search-terms-in-db`, the SDK
   `(search-terms …)`), over a hand-built db: BM25 over term + ancestors +
   mentioning propositions, hits as {:id :title :score :tags}, class filter by
   ancestor, deterministic across calls."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.ops.sdk.corpus :as corpus]))

(def ^:private db
  {:propositions [{:r "p/knows" :a {:term "store/datalevin"} :b {:term "store/compact-dir"}}
                  {:r "p/uses" :a {:term "store/compact-dir"} :b {:term "store/datalevin"}}
                  {:r "rdfs/subClassOf" :a {:term "store/datalevin"} :b {:term "store/Engine"}}
                  {:r "p/knows" :a {:term "ui/dashboard"} :b {:term "ui/view"}}]})

(deftest search-terms-ranks-terms-not-files
  (let [hits (corpus/search-terms-in-db db "datalevin compact" {:k 10})]
    (is (seq hits))
    (testing "hit shape is exactly the K6 contract"
      (doseq [h hits]
        (is (= #{:id :title :score :tags} (set (keys h))) (pr-str h))
        (is (number? (:score h)))))
    (testing "both store terms rank above the unrelated ui terms"
      (is (= #{"store/datalevin" "store/compact-dir"}
             (set (map :id (take 2 hits))))))
    (is (= hits (corpus/search-terms-in-db db "datalevin compact" {:k 10}))
        "deterministic: same query, same order")))

(deftest search-terms-title-tags-and-class-filter
  (let [hits (corpus/search-terms-in-db db "datalevin" {})]
    (is (= "datalevin" (:title (first hits))))
    (is (some #{"store/Engine"} (:tags (first hits)))
        "tags are the term's ancestors (declared subClassOf)"))
  (testing ":class keeps only terms that are or descend from it (the class itself included)"
    (let [hits (corpus/search-terms-in-db db "datalevin compact"
                                          {:class "store/Engine"})]
      (is (seq hits))
      (is (every? #{"store/datalevin" "store/Engine"} (map :id hits)))
      (is (= "store/datalevin" (:id (first hits))))))
  (testing ":k caps the hits"
    (is (= 1 (count (corpus/search-terms-in-db db "store" {:k 1}))))))

(deftest search-terms-blank-query-answers-nothing
  (is (= [] (corpus/search-terms-in-db db "  " {}))))
