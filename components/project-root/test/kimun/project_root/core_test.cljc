(ns kimun.project-root.core-test
  "Which directory is the project of a working directory."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-root.interface :as roots]))

(defn- with-tree
  "Calls `(f at)` with a temp directory holding the directories `dirs`, `at` giving the
   real path of one of them."
  [dirs f]
  (let [base (fs/real-path (fs/create-temp-dir {:prefix "kimun-root-"}))]
    (try
      (doseq [d dirs] (fs/create-dirs (fs/path base d)))
      (f (fn [rel] (str (fs/normalize (fs/path base rel)))))
      (finally (fs/delete-tree base)))))

(deftest the-nearest-declarations-inside-the-repository
  (with-tree ["p/.git" "p/kimun" "p/src/deep" "p/mod/kimun" "p/mod/src"]
    (fn [at]
      (is (= (at "p") (roots/project-root (at "p/src/deep"))))
      (is (= (at "p/mod") (roots/project-root (at "p/mod/src")))))))

(deftest nothing-above-the-repository-counts
  (with-tree ["p/kimun" "p/sub/other/.git" "p/sub/other/src" "p/wt/src" "p/loose/src"]
    (fn [at]
      (is (= (at "p/sub/other") (roots/project-root (at "p/sub/other/src"))))
      (testing "a worktree and a submodule have a file .git"
        (spit (at "p/wt/.git") "gitdir: elsewhere\n")
        (is (= (at "p/wt") (roots/project-root (at "p/wt/src")))))
      (testing "without git it goes up as far as needed"
        (is (= (at "p") (roots/project-root (at "p/loose/src"))))))))

(deftest a-kimun-directory-that-is-a-repository-declares-nothing
  (with-tree ["p/kimun/.git" "p/empty/src"]
    (fn [at]
      (is (nil? (roots/declarations-dir (at "p"))))
      (is (= (at "p/empty/src") (roots/project-root (at "p/empty/src")))))))
