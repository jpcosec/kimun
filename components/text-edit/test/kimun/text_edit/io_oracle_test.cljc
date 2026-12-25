(ns kimun.text-edit.io-oracle-test
  "Differential oracle tests for T10a (`rg --json` vs pure Clojure grep,
   `git merge-file` vs `projection/merge3`)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.versioned-write.interface.merge :as merge-lib]
            [kimun.project-files.interface.project-files :as grep]
            [kimun.text-edit.provider :as provider]))

(deftest grep-rg-vs-clojure-differential-oracle-test
  (if-not (fs/which "rg")
    (println "SKIP grep-rg-vs-clojure-differential-oracle-test: rg unavailable")
    (let [dir (str (fs/create-temp-dir {:prefix "kimun-grep-oracle-"}))]
      (try
        (spit (str (fs/path dir "a.txt")) "alpha\nBeta target\ngamma\n")
        (spit (str (fs/path dir "b.md")) "line 1\ntarget here\nline 3\n")
        (spit (str (fs/path dir "c.txt")) "nothing matches\n")
        (doseq [[label pat opts]
                [["regex" "ta[a-z]+" {}]
                 ["literal" "Beta target" {:literal true}]
                 ["ignore-case" "beta" {:ignore-case true}]
                 ["glob" "target" {:glob "*.md"}]
                 ["context" "target" {:context 1}]]]
          (testing label
            (let [rg-res (grep/grep-project dir pat (assoc opts :engine :rg))
                  clj-res (grep/grep-project dir pat (assoc opts :engine :clojure))]
              (is (= clj-res rg-res) (str "mismatch on " label)))))
        (finally
          (fs/delete-tree dir))))))

(deftest merge3-git-vs-clojure-differential-oracle-test
  (testing "clean non-overlapping 3-way merge matches"
    (let [base "a\nb\nc\nd\n"
          ours "A\nb\nc\nd\n"
          theirs "a\nb\nc\nD\n"
          g (provider/git-merge3 base ours theirs)
          c (merge-lib/merge3 base ours theirs)]
      (is (false? (:conflict? g)))
      (is (= (:merged c) (:text g)))))

  (testing "overlapping edit reports conflict in both engines"
    (let [base "a\nb\nc\n"
          ours "X\nb\nc\n"
          theirs "Y\nb\nc\n"
          g (provider/git-merge3 base ours theirs)
          c (merge-lib/merge3 base ours theirs)]
      (is (true? (:conflict? g)))
      (is (seq (:conflicts c)))
      (is (seq (:conflicts g))))))
