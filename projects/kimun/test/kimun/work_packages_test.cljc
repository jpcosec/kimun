(ns kimun.work-packages-test
  "Runs the tests of the `work/flow` package (`kimun/packages/work/flow`) with the project's suite."
  (:require [babashka.process :as process]
            [clojure.test :as t :refer [deftest is]]))

(load-file "kimun/packages/work/flow/test/work/flow_test.cljc")

(deftest work-flow-package
  (is (zero? (let [r (t/run-tests 'work.flow-test)] (+ (:fail r) (:error r))))))

(deftest work-flow-moves-on-babashka
  ;; the machine is for agents that run on Babashka: the same package tests, there
  (let [res (process/shell {:continue true :out :string :err :string} "bb" "-e"
                           (str "(load-file \"kimun/packages/work/flow/test/work/flow_test.cljc\")"
                                "(let [r (clojure.test/run-tests 'work.flow-test)]"
                                "  (System/exit (if (zero? (+ (:fail r) (:error r))) 0 1)))"))]
    (is (zero? (:exit res)) (str (:out res) (:err res)))))
