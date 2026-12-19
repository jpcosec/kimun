(ns kimun.workspace-io.io-oracle-test
  "Differential oracle tests for T10a (`rg --json` vs pure Clojure grep,
   `git merge-file` vs `projection/merge3`, and lossless `rewrite-clj` edits)."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.projection.interface.merge :as merge-lib]
            [kimun.workspace-io.interface.clj-edit :as clj-edit]
            [kimun.workspace-io.interface.grep :as grep]
            [kimun.workspace-io.interface.provider :as provider]))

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

(deftest rewrite-clj-lossless-edit-test
  (let [src (str ";; header comment kept\n"
                 "(ns demo.core \"Demo\")\n\n"
                 ";; keep this note\n"
                 "(isa alpha Beta)\n\n"
                 "^{:by \"jp\"} (isa gamma Delta)\n")]
    (testing "append preserves comments and existing forms"
      (let [out (clj-edit/append-top-level-form src "(isa eps Zeta)")]
        (is (str/includes? out ";; header comment kept"))
        (is (str/includes? out ";; keep this note"))
        (is (str/includes? out "(isa eps Zeta)"))))

    (testing "remove strips target form even with metadata and preserves comments"
      (let [{:keys [text removed?]} (clj-edit/remove-top-level-form src '(isa gamma Delta))]
        (is (true? removed?))
        (is (str/includes? text ";; keep this note"))
        (is (not (str/includes? text "gamma Delta")))))

    (testing "replace swaps matched form cleanly"
      (let [{:keys [text replaced?]} (clj-edit/replace-top-level-form src '(isa alpha Beta) "(isa alpha Omega)")]
        (is (true? replaced?))
        (is (str/includes? text "(isa alpha Omega)"))
        (is (str/includes? text ";; keep this note"))))))
