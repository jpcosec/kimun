(ns kimun.command.commands.declare-test
  "Direct tests of `kimun.face.cli.commands.declare`: dispatch, the `answer` envelopes and
   metadata, and the `generate --check` failure on files that differ."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.declare :as declare-cmd]
            [kimun.declaration-files.interface.declaration-files :as ops]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(defn- err-data [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (ex-data e))))

(deftest dispatch-rejects-unknown-or-missing-subcommands
  (testing "unknown and missing subcommands are cli/usage naming the group"
    (is (= :cli/usage (err-type #(declare-cmd/dispatch "nope" [] {} {}))))
    (is (= :cli/usage (err-type #(declare-cmd/dispatch nil [] {} {}))))
    (let [d (err-data #(declare-cmd/dispatch "nope" [] {} {}))]
      (is (= "declare" (:group d)))
      (is (= "nope" (:subcommand d)))))
  (testing "every documented subcommand is in the commands table"
    (is (= #{"read" "anchors" "add" "remove" "terms" "about" "sharing" "without" "members" "generate" "preview"}
           (set (keys declare-cmd/commands))))))

(deftest answer-wraps-the-ops-result-with-its-envelope-and-metadata
  (let [seen (atom nil)]
    (with-redefs [ops/read-files (fn [files opts ctx]
                                   (reset! seen [files opts ctx])
                                   (with-meta {:data {:files [] :summary {:files 0}}}
                                     {:reading-errors [:kept]}))]
      (let [e (declare-cmd/dispatch "read" ["kimun/a.clj"] {:declared-only true} {:cwd "/p"})]
        (is (= [["kimun/a.clj"] {:declared-only true} {:cwd "/p"}] @seen))
        (is (true? (:ok e)))
        (is (= "declare read" (:command e)))
        (is (= {:files [] :summary {:files 0}} (:data e)))
        (is (= [:kept] (:reading-errors (meta e))))))))

(deftest generate-check-fails-only-when-a-file-differs-or-is-orphan
  (let [rows [{:path "docs/a.md" :status :same}
              {:path "docs/b.md" :status :differs}]]
    (with-redefs [ops/generate! (fn [_ opts _]
                                 {:check? (boolean (:check opts))
                                  :data {:files rows
                                         :summary {:files 2 :differs 1 :same 1}}})]
      (testing "--check with a differing file is declare/generated-differs exit 3"
        (let [e (declare-cmd/dispatch "generate" [] {:check true} {})]
          (is (false? (:ok e)))
          (is (= 3 (:exit e)))
          (is (= "declare/generated-differs" (get-in e [:error :type])))
          (is (= 2 (get-in e [:error :data :summary :files])))))
      (testing "without --check the same rows are a plain success"
        (let [e (declare-cmd/dispatch "generate" [] {} {})]
          (is (true? (:ok e)))
          (is (= "declare generate" (:command e)))
          (is (= rows (get-in e [:data :files])))))
      (testing "--check with everything same is a success"
        (with-redefs [ops/generate! (fn [_ _ _]
                                      {:check? true
                                       :data {:files [{:path "docs/a.md" :status :same}]}})]
          (let [e (declare-cmd/dispatch "generate" [] {:check true} {})]
            (is (true? (:ok e)))
            (is (= "declare generate --check" (:command e)))))))))
