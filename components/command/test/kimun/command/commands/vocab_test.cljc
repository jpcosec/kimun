(ns kimun.command.commands.vocab-test
  "Direct tests of `kimun.face.cli.commands.vocab`: the `vocab` dispatch and the three
   outcomes of `check` (stale → 2, roundtrip mismatch → 3, clean → 0), with `kimun.vocabulary.core`
   replaced at the boundary so the branch logic is tested without the semantic adapter."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.vocab :as vocab-cmd]
            [kimun.vocabulary.interface.vocabulary :as ops-vocab]))

(deftest dispatch-answers-unknown-and-missing-subcommands
  (testing "missing subcommand"
    (let [e (vocab-cmd/dispatch nil [] {} {})]
      (is (false? (:ok e)))
      (is (= "cli/usage" (get-in e [:error :type])))
      (is (= 6 (:exit e)))
      (is (= ["check" "compile"] (get-in e [:error :data :known])))))
  (testing "unknown subcommand"
    (let [e (vocab-cmd/dispatch "nope" [] {} {})
          msg (get-in e [:error :message])]
      (is (= 6 (:exit e)))
      (is (re-find #"unknown subcommand `vocab nope`" msg))
      (is (= "nope" (get-in e [:error :data :subcommand]))))))

(deftest compile-passes-ops-vocab-answer-through
  (let [seen (atom nil)]
    (with-redefs [ops-vocab/compile! (fn [args opts ctx]
                                       (reset! seen [args opts ctx])
                                       {:prefix "demo" :ns "vocab.demo"})]
      (let [e (vocab-cmd/dispatch "compile" ["vocab/demo.ttl"] {:prefix "demo"} {:cwd "/p"})]
        (is (true? (:ok e)))
        (is (= "vocab compile" (:command e)))
        (is (= {:prefix "demo" :ns "vocab.demo"} (:data e)))
        (is (= [["vocab/demo.ttl"] {:prefix "demo"} {:cwd "/p"}] @seen))))))

(deftest check-answers-a-stale-vocabulary-with-two
  (with-redefs [ops-vocab/check-all (fn [_ _ _]
                                      {:results [{:prefix "a" :status :stale}
                                                 {:prefix "b" :status :ok}]
                                       :stale [{:prefix "a"}]
                                       :mismatches []})]
    (let [e (vocab-cmd/dispatch "check" [] {} {})]
      (is (false? (:ok e)))
      (is (= "vocab/stale" (get-in e [:error :type])))
      (is (= 2 (:exit e)))
      (is (= ["a"] (get-in e [:error :data :stale])))
      (is (= 2 (count (get-in e [:error :data :results])))))))

(deftest check-answers-a-roundtrip-mismatch-with-three
  (with-redefs [ops-vocab/check-all (fn [_ _ _]
                                      {:results [{:prefix "a" :status :mismatch}]
                                       :stale []
                                       :mismatches [{:prefix "a"}]})]
    (let [e (vocab-cmd/dispatch "check" ["a"] {} {})]
      (is (= "vocab/roundtrip-mismatch" (get-in e [:error :type])))
      (is (= 3 (:exit e)))
      (is (= ["a"] (get-in e [:error :data :mismatches]))))))

(deftest check-answers-a-clean-check-with-its-counts
  (with-redefs [ops-vocab/check-all (fn [_ _ _]
                                      {:results [{:prefix "a" :status :ok}
                                                 {:prefix "b" :status :ok}]
                                       :stale []
                                       :mismatches []})]
    (let [e (vocab-cmd/dispatch "check" [] {} {})]
      (is (true? (:ok e)))
      (is (= "vocab check" (:command e)))
      (is (= {:checked 2 :stale 0 :mismatches 0
              :results [{:prefix "a" :status :ok} {:prefix "b" :status :ok}]}
             (:data e))))))
