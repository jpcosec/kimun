(ns kimun.embeddings.embedder-test
  "The embedder: it waits for the pending vectors, and answers nil when the adapter fails,
   when the deadline passes, when there are no texts, or when the adapter is not active.
   The adapter is replaced with a stand-in, so no model is needed."
  (:require [clojure.test :refer [deftest is]]
            [kimun.embeddings.core :as embeddings]))

(deftest embedder-waits-until-the-vectors-are-there
  (let [left (atom 2)]
    (with-redefs [embeddings/active? (constantly true)
                  kimun.embeddings.core/request (fn [_]
                                                    (if (pos? (swap! left dec))
                                                      {"pending" @left}
                                                      {"vectors" [[0.1 0.2] [0.3 0.4]]}))]
      (is (= [[0.1 0.2] [0.3 0.4]] ((embeddings/embedder {:timeout-ms 5000}) ["a" "b"]))))))

(deftest embedder-asks-for_the_texts_without_a_query
  (let [seen (atom nil)]
    (with-redefs [embeddings/active? (constantly true)
                  kimun.embeddings.core/request (fn [payload]
                                                    (reset! seen payload)
                                                    {"vectors" [[1.0]]})]
      (is (= [[1.0]] ((embeddings/embedder) ["a"])))
      (is (= {"texts" ["a"]} @seen)))))

(deftest embedder-answers-nil-when-the-deadline-passes
  (with-redefs [embeddings/active? (constantly true)
                kimun.embeddings.core/request (constantly {"pending" 3})]
    (is (nil? ((embeddings/embedder {:timeout-ms 30}) ["a"])))))

(deftest embedder-answers-nil-when-the-adapter-fails
  (with-redefs [embeddings/active? (constantly true)
                kimun.embeddings.core/request (constantly nil)]
    (is (nil? ((embeddings/embedder) ["a"])))))

(deftest embedder-answers-nil-without-texts
  (with-redefs [embeddings/active? (constantly true)
                kimun.embeddings.core/request (constantly {"vectors" [[1.0]]})]
    (is (nil? ((embeddings/embedder) [])))
    (is (nil? ((embeddings/embedder) nil)))))

(deftest embedder-is-nil-without-the-adapter
  (with-redefs [embeddings/active? (constantly false)]
    (is (nil? (embeddings/embedder)))
    (is (nil? (embeddings/embedder {:timeout-ms 10})))))
