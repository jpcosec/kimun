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
  (let [hits (corpus/search-terms-in-db db "datalevin compact" {:k 10 :ranker :bm25})]
    (is (seq hits))
    (testing "hit shape is exactly the K6 contract"
      (doseq [h hits]
        (is (= #{:id :title :score :tags :ranker} (set (keys h))) (pr-str h))
        (is (= "bm25" (:ranker h)))
        (is (number? (:score h)))))
    (testing "both store terms rank above the unrelated ui terms"
      (is (= #{"store/datalevin" "store/compact-dir"}
             (set (map :id (take 2 hits))))))
    (is (= hits (corpus/search-terms-in-db db "datalevin compact" {:k 10 :ranker :bm25}))
        "deterministic: same query, same order")))

(deftest search-terms-title-tags-and-class-filter
  (let [hits (corpus/search-terms-in-db db "datalevin" {:ranker :bm25})]
    (is (= "Datalevin store" (:title (first hits)))
        "title is the declared dcterms:title when there is one")
    (is (some #{"store/Engine"} (:tags (first hits)))
        "tags are the term's ancestors (declared subClassOf)")
    (is (= "dashboard" (:title (first (corpus/search-terms-in-db db "dashboard" {:ranker :bm25}))))
        "without a declared title, the id's last segment is the title"))
  (testing ":class keeps the class, its subclasses and its instances (isa)"
    (let [hits (corpus/search-terms-in-db db "engine"
                                          {:class "store/Engine" :ranker :bm25})]
      (is (seq hits))
      (is (every? #{"store/datalevin" "store/Engine" "ui/dashboard"} (map :id hits)))
      (is (contains? (set (map :id hits)) "ui/dashboard")
          "an instance of the class is kept, not only the class and subclasses")))
  (testing ":k caps the hits"
    (is (= 1 (count (corpus/search-terms-in-db db "store" {:k 1 :ranker :bm25}))))))

(deftest search-terms-title-through-the-id-path-link
  ;; tutor_apoe alert: the hit's term is the file path, the declared title sits
  ;; on the frontmatter id term; a proposition links them (isa/co-occurrence)
  ;; or the reading provenance does (:source path).
  (let [db2 {:propositions [{:r "p/isa" :a {:term "docs/atom-x.md"} :b {:term "atom-x"}
                             :source {:path "docs/atom-x.md"}}
                            {:r "vocab.dcterms/title" :a {:term "atom-x"}
                             :b {:literal "Título X" :lang "es"} :source {:path "docs/atom-x.md"}}
                            {:r "p/knows" :a {:term "docs/atom-x.md"} :b {:term "ui/view"}}]}
        hits (corpus/search-terms-in-db db2 "atom" {:ranker :bm25})]
    (is (= "Título X" (:title (first (filter #(= "docs/atom-x.md" (:id %)) hits)))))))

(deftest search-terms-title-from-a-plain-string-literal
  ;; tutor_apoe: (dcterms/title atom "texto") stores :b as a bare string
  (let [d {:propositions [{:r "vocab.dcterms/title" :a {:term "atom-y"} :b "El átomo Y"}
                          {:r "p/knows" :a {:term "atom-y"} :b {:term "z"}}]}]
    (is (= "El átomo Y" (:title (first (corpus/search-terms-in-db d "atom" {:ranker :bm25})))))))

(deftest search-eval-gives-rank-hit-and-mrr
  ;; tutor_apoe (2026-12-15): evaluate the search against a question set
  (let [qs [{"id" "q1" "question" "datalevin" "expected_atom_ids" ["datalevin"]
             "expected_tags" ["store/Engine"]}
            {"id" "q2" "question" "dashboard" "expected_atom_ids" ["ui/dashboard"]}
            {"id" "q3" "question" "nothing matches this" "expected_atom_ids" ["missing"]}
            {"id" "out" "question" "unrelated" "expected_atom_ids" []}]
        r (corpus/search-eval-in-db db qs {:k 2 :ranker :bm25})
        by-id (into {} (map (juxt :id identity)) (:questions r))]
    (is (= 1 (:rank (by-id "q1"))) "a context-qualified id matches its expected last segment")
    (is (true? (:tag-hit? (by-id "q1"))) "the expected tag is an ancestor of a top hit")
    (is (= 1 (:rank (by-id "q2"))))
    (is (nil? (:rank (by-id "q3"))))
    (is (= 3 (get-in r [:aggregate :n])) "the out-of-coverage question does not count")
    (is (< (Math/abs (- (/ 2.0 3) (get-in r [:aggregate :hit-at-1]))) 1e-9))
    (is (< (Math/abs (- (/ 2.0 3) (get-in r [:aggregate :mrr]))) 1e-9))
    (is (= ["out"] (mapv :id (:out-of-coverage r))))
    (is (= r (corpus/search-eval-in-db db qs {:k 2 :ranker :bm25})) "deterministic")))

(deftest search-terms-blank-query-answers-nothing
  (is (= [] (corpus/search-terms-in-db db "  " {:ranker :bm25}))))

(deftest the-public-interface-takes-a-db-or-a-session
  ;; legos (2026-12-16) consumes only kimun.<c>.interface.*
  (let [iface-db (requiring-resolve 'kimun.ops.interface.sdk.corpus/search-terms-in-db)
        iface-s (requiring-resolve 'kimun.ops.interface.sdk.corpus/search-terms)
        open (requiring-resolve 'kimun.session.interface.session/open)
        s (open {:host @(requiring-resolve 'kimun.ports.interface.default/host)})]
    (is (= "store/datalevin" (:id (first (iface-db db "datalevin" {:k 3 :ranker :bm25})))))
    (is (vector? (iface-s s "anything" {:k 3 :ranker :bm25})) "the session variant answers over the session's db")))

(deftest embeddings-rank-when-active-and-bm25-otherwise
  ;; owner (2026-12-16): optional embeddings, offered and used once active
  (let [fake (fn [texts]
               ;; a 2-d embedding: "datalevin" texts point along x, the rest along y
               (mapv (fn [s] (if (re-find #"(?i)datalevin|almac" s) [1.0 0.0] [0.0 1.0])) texts))]
    (testing ":ranker :embedding ranks purely by the embedder and says so"
      (let [hits (corpus/search-terms-in-db db "almacén" {:k 2 :embed-fn fake :ranker :embedding})]
        (is (= "store/datalevin" (:id (first hits))) "semantic match with no lexical overlap")
        (is (every? #(= "embedding" (:ranker %)) hits))))
    (testing "by default, with an active embedder, BM25 and embeddings are fused (RRF)"
      (let [hits (corpus/search-terms-in-db db "almacén" {:k 2 :embed-fn fake})]
        (is (= "store/datalevin" (:id (first hits))))
        (is (every? #(= "hybrid" (:ranker %)) hits))))
    (testing "an embedder that fails falls back to BM25"
      (let [hits (corpus/search-terms-in-db db "datalevin" {:k 2 :embed-fn (constantly nil)})]
        (is (every? #(= "bm25" (:ranker %)) hits))))
    (testing ":ranker :bm25 forces the lexical ranker even with an embedder"
      (is (every? #(= "bm25" (:ranker %))
                  (corpus/search-terms-in-db db "datalevin" {:k 2 :embed-fn fake :ranker :bm25}))))))

(deftest vocabulary-terms-are-out-unless-asked
  ;; legos (2026-12-16): imported vocab.* terms crowded out the project's pieces
  (let [d {:propositions [{:r "p/knows" :a {:term "piece.effect-undo"} :b {:term "vocab.dcterms/isReplacedBy"}}
                          {:r "vocab.rdfs/comment" :a {:term "vocab.dcterms/isReplacedBy"} :b "undo replaced"}]}]
    (is (= ["piece.effect-undo"] (mapv :id (corpus/search-terms-in-db d "effect undo replaced" {:k 5 :ranker :bm25}))))
    (is (some #(= "vocab.dcterms/isReplacedBy" (:id %))
              (corpus/search-terms-in-db d "effect undo replaced" {:k 5 :ranker :bm25 :vocab? true})))))

(deftest the-embedded-text-carries-the-declared-description
  ;; legos (2026-12-16): a piece whose description says "revert" must reach the embedder
  (let [seen (atom [])
        d {:propositions [{:r "vocab.dcterms/description" :a {:term "piece.effect-undo"}
                           :b "Revierte los cambios hechos a archivos"}]}]
    (corpus/search-terms-in-db d "deshacer" {:k 3 :ranker :embedding
                                             :embed-fn (fn [texts] (swap! seen into texts) (mapv (fn [_] [1.0]) texts))})
    (is (some #(clojure.string/includes? % "Revierte los cambios") @seen))))

