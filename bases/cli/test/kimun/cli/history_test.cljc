(ns kimun.cli.history-test
  "`kimun history revert` says what it did: what it reverted, that there was
   nothing left to revert, or the conflict that stopped it."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(defn- write! [dir text]
  (get-in (run-cli dir "eval" (str "(write-file! \"a.md\" " (pr-str text) ")") "--format" "json")
          [:data :value :activity :id]))

(deftest revert-answers-what-happened
  (let [dir (str (ktu/temp-dir "kimun-history-cli-"))
        _ (spit (str dir "/a.md") "one\n")
        first-id (write! dir "two\n")
        second-id (write! dir "three\n")]
    (testing "a conflict fails, names the file and writes nothing"
      (let [e (run-cli dir "history" "revert" first-id)]
        (is (false? (:ok e)) (pr-str e))
        (is (= "write/conflict" (get-in e [:error :type])))
        (is (= 4 (:exit e)))
        (is (= ["a.md"] (mapv :path (get-in e [:error :data :conflicts]))))
        (is (= "three\n" (slurp (str dir "/a.md"))))))
    (testing "a revert says what it reverted"
      (let [e (run-cli dir "history" "revert" second-id)]
        (is (true? (:ok e)) (pr-str e))
        (is (= "history revert" (:command e)))
        (is (= "reverted" (name (get-in e [:data :status]))))
        (is (= [second-id] (get-in e [:data :reverted])))
        (is (= "two\n" (slurp (str dir "/a.md"))))))
    (testing "and that there was nothing left to revert"
      (let [e (run-cli dir "history" "revert" second-id)]
        (is (true? (:ok e)) (pr-str e))
        (is (= "already-reverted" (name (get-in e [:data :status]))))
        (is (= [] (get-in e [:data :reverted])))
        (is (= [second-id] (get-in e [:data :already-reverted])))))))
