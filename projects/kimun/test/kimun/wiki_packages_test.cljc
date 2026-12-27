(ns kimun.wiki-packages-test
  "Runs the tests of the `wiki/*` packages (`kimun/packages/wiki`) with the project's suite."
  (:require [clojure.test :as t :refer [deftest is]]))

(load-file "kimun/packages/wiki/core/test/wiki/core_test.cljc")
(load-file "kimun/packages/wiki/docs/test/wiki/docs_test.cljc")

(deftest wiki-core-package
  (is (zero? (let [r (t/run-tests 'wiki.core-test)] (+ (:fail r) (:error r))))))

(deftest wiki-docs-package
  (is (zero? (let [r (t/run-tests 'wiki.docs-test)] (+ (:fail r) (:error r))))))
