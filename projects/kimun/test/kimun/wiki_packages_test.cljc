(ns kimun.wiki-packages-test
  "Runs the tests of the `wiki/core` package (`kimun/packages/wiki/core`) with the project's suite."
  (:require [clojure.test :as t :refer [deftest is]]))

(load-file "kimun/packages/wiki/core/test/wiki/core_test.cljc")

(deftest wiki-core-package
  (is (zero? (let [r (t/run-tests 'wiki.core-test)] (+ (:fail r) (:error r))))))
