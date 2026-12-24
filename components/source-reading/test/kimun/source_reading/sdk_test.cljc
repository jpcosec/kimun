(ns kimun.source-reading.sdk-test
  "Tests of the support group of the SDK."
  (:require [clojure.test :refer [deftest is]]
            [kimun.source-reading.sdk :as sdk]))

(deftest the-view-answer-is-annotated-with-certainty-by-the-operation
  ;; Moved from views-test: view-data no longer knows Sostén; the `view-data`
  ;; operation adds each node's :certainty and the zone count to :looked.
  (let [with-certainty @#'sdk/with-certainty
        vd {:looked {:mode "focus"} :nodes [{:id "A" :kind "term"} {:id "D"} {:id "B"}]}
        res (with-certainty vd {"A" :moved "D" :firm "C" :loose})]
    (is (= {:mode "focus" :certainty {:firm 1 :moved 1 :loose 0 :none 1}} (:looked res))
        "C is not in the zone, so it is not counted")
    (is (= {"A" :moved "D" :firm} (into {} (keep #(when (:certainty %) [(:id %) (:certainty %)])) (:nodes res))))
    (is (= [{:id "A" :kind "term" :certainty :moved} {:id "D" :certainty :firm} {:id "B"}] (:nodes res))
        "the node keeps its keys; only :certainty is added, last")))
