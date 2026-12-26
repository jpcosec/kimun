(ns kimun.work-packages-test
  "Runs the tests of the `work/flow` package (`kimun/packages/work/flow`) with the project's suite."
  (:require [clojure.test :as t :refer [deftest is]]))

(load-file "kimun/packages/work/flow/test/work/flow_test.cljc")

(deftest work-flow-package
  (is (zero? (let [r (t/run-tests 'work.flow-test)] (+ (:fail r) (:error r))))))
