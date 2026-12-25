(ns kimun.test-util.interface-test
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [kimun.test-util.interface :as ktu]
            [kimun.test-util.core :as core]))

(deftest temporaries-live-inside-the-root-of-the-run
  (doseq [p [(ktu/temp-dir) (ktu/temp-dir "x-") (ktu/temp-file "y-") (ktu/temp-file "y-" ".md")]]
    (is (fs/exists? p))
    (is (str/starts-with? p (core/root)))))
