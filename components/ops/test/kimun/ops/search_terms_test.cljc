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
                  {:r "p/isa" :a {:term "ui/dashboard"} :b {:term "store/Engine"}}
                  {:r "vocab.dcterms/title" :a {:term "store/datalevin"} :b {:literal "Datalevin store" :lang "en"}}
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
    (is (= "Datalevin store" (:title (first hits)))
        "title is the declared dcterms:title when there is one")
    (is (some #{"store/Engine"} (:tags (first hits)))
        "tags are the term's ancestors (declared subClassOf)")
    (is (= "dashboard" (:title (first (corpus/search-terms-in-db db "dashboard" {}))))
        "without a declared title, the id's last segment is the title"))
  (testing ":class keeps the class, its subclasses and its instances (isa)"
    (let [hits (corpus/search-terms-in-db db "engine"
                                          {:class "store/Engine"})]
      (is (seq hits))
      (is (every? #{"store/datalevin" "store/Engine" "ui/dashboard"} (map :id hits)))
      (is (contains? (set (map :id hits)) "ui/dashboard")
          "an instance of the class is kept, not only the class and subclasses")))
  (testing ":k caps the hits"
    (is (= 1 (count (corpus/search-terms-in-db db "store" {:k 1}))))))

(deftest search-terms-title-through-the-id-path-link
  ;; tutor_apoe alert: the hit's term is the file path, the declared title sits
  ;; on the frontmatter id term; a proposition links them (isa/co-occurrence)
  ;; or the reading provenance does (:source path).
  (let [db2 {:propositions [{:r "p/isa" :a {:term "docs/atom-x.md"} :b {:term "atom-x"}
                             :source {:path "docs/atom-x.md"}}
                            {:r "vocab.dcterms/title" :a {:term "atom-x"}
                             :b {:literal "Título X" :lang "es"} :source {:path "docs/atom-x.md"}}
                            {:r "p/knows" :a {:term "docs/atom-x.md"} :b {:term "ui/view"}}]}
        hits (corpus/search-terms-in-db db2 "atom" {})]
    (is (= "Título X" (:title (first (filter #(= "docs/atom-x.md" (:id %)) hits)))))))

(deftest search-terms-blank-query-answers-nothing
  (is (= [] (corpus/search-terms-in-db db "  " {}))))
