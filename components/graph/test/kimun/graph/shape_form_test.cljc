(ns kimun.graph.shape-form-test
  (:require [clojure.test :refer [deftest is]]
            [kimun.graph.shape-form :as shape-form]))

(deftest anonymous-shapes-are-labelled-the-same-however-printing-is-set
  (let [labelled (fn [maps?]
                   (binding [*print-namespace-maps* maps?]
                     (doall (shape-form/shape-statements identity 'S "salt"
                                                         ["vocab.sh/property" {:kimun/shape-map [["vocab.sh/path" 'x]]}]))))]
    (is (= (labelled false) (labelled true)))))
