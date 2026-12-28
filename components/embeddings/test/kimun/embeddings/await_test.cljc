(ns kimun.embeddings.await-test
  "The wait for pending vectors of a ranker asked by hand: it asks again until they are
   there, and gives up at the deadline with the last answer, stopping nothing."
  (:require [clojure.test :refer [deftest is]]
            [kimun.embeddings.core :as embeddings]))

(deftest await-asks-until-nothing-is-pending
  (let [left (atom 3)
        ask (fn [] (if (pos? (swap! left dec)) {:pending @left} {:scores [1.0]}))]
    (is (= {:scores [1.0]} (embeddings/await-answer ask 5000 1)))
    (is (= 0 @left))))

(deftest await-gives-up-at-the-deadline
  (is (= {:pending 7} (embeddings/await-answer (constantly {:pending 7}) 20 1)))
  (is (nil? (embeddings/await-answer (constantly nil) 20 1)) "a failing adapter is not waited for"))
