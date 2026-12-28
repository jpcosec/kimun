(ns kimun.search.pending-test
  "While embeddings are still being computed the default search answers BM25 with a
   warning, it is hybrid once they are done, scored in the adapter it orders as scored
   from the vectors, and `search-eval` never mixes rankers."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.envelope.interface :as env]
            [kimun.search.core :as corpus]))

(def db
  {:propositions [{:r "knows" :a {:term "store/lmdbstore"} :b {:term "store/compact"}}
                  {:r "knows" :a {:term "ui/dashboard"} :b {:term "ui/view"}}]
   :relations {"knows" "d"}})

(defn- embed
  "A 2-d embedding: texts naming lmdbstore point along x, the rest along y."
  [texts]
  (mapv (fn [s] (if (str/includes? s "lmdbstore") [1.0 0.0] [0.6 0.8])) texts))

(defn- score
  "What the adapter answers for the vectors of `embed`."
  [query texts]
  (let [[q & vs] (embed (cons query texts))]
    {:scores (mapv (fn [v] (reduce + 0.0 (map * q v))) vs)}))

(defn- warned
  "`[result warnings]` of `(f)` run as a command runs it."
  [f]
  (let [result (atom nil)
        envelope (env/collecting-notices #(do (reset! result (f)) {:ok true :warnings []}))]
    [@result (:warnings envelope)]))

(deftest pending-embeddings-answer-bm25-with-a-warning
  (let [pending (fn [_ _] {:pending 4})
        [hits warnings] (warned #(corpus/search-terms-in-db db "lmdbstore" {:score-fn pending}))]
    (is (= (corpus/search-terms-in-db db "lmdbstore" {:ranker :bm25}) hits))
    (is (= 1 (count warnings)) (pr-str warnings))
    (is (str/includes? (first warnings) "4 embeddings"))))

(deftest scored-in-the-adapter-orders-as-scored-from-the-vectors
  (doseq [ranker [nil :hybrid :embedding]
          query ["lmdbstore" "view" "almacén"]]
    (testing (str ranker " " query)
      (let [o (cond-> {:k 10} ranker (assoc :ranker ranker))
            [hits warnings] (warned #(corpus/search-terms-in-db db query (assoc o :score-fn score)))]
        (is (= (corpus/search-terms-in-db db query (assoc o :embed-fn embed)) hits))
        (is (= [] warnings))))))

(def questions
  [{:id "q1" :question "lmdbstore" :expected_atom_ids ["store/lmdbstore"]}
   {:id "q2" :question "view" :expected_atom_ids ["ui/view"]}])

(deftest search-eval-does-not-mix-rankers
  (testing "embeddings ready halfway through the set: all of it by BM25, and it says so"
    (let [calls (atom 0)
          later (fn [q ts] (if (= 1 (swap! calls inc)) {:pending 3} (score q ts)))
          [r warnings] (warned #(corpus/search-eval-in-db db questions {:score-fn later}))]
      (is (= "bm25" (:ranker r)))
      (is (= 3 (:pending r)))
      (is (= (:questions r) (:questions (corpus/search-eval-in-db db questions {:ranker :bm25}))))
      (is (= 1 (count warnings)) (pr-str warnings))))
  (testing "with every embedding there it is hybrid"
    (let [[r warnings] (warned #(corpus/search-eval-in-db db questions {:score-fn score}))]
      (is (= "hybrid" (:ranker r)))
      (is (not (contains? r :pending)))
      (is (= [] warnings)))))
