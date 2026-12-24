(ns kimun.language-contract.core-test
  "The generic contract of a language (`kimun.kernel.trees.language`): what a language map
   must hold, how the one that reads a path is chosen, and the error of a malformed locator."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.language-contract.core :as language]))

(def ^:private toy
  {:id :toy
   :accepts? #(boolean (re-find #"\.toy$" %))
   :locator (fn [_ _ _] nil)
   :parts (fn [_ _] [])
   :find (fn [_ _] [])})

(defn- error-of [f]
  (try (f) nil (catch clojure.lang.ExceptionInfo e (assoc (ex-data e) :message (ex-message e)))))

(deftest a-language-is-a-map-of-functions
  (is (= [] (language/problems toy)))
  (is (= toy (language/check toy)))
  (is (= [] (language/problems (assoc toy :states (fn [_ _ _] {}) :unsupported "why"))))
  (testing "every missing or ill-typed key is named"
    (is (= ["missing key :find"] (language/problems (dissoc toy :find))))
    (is (= [":id must be a keyword, got \"toy\""] (language/problems (assoc toy :id "toy"))))
    (is (= [":parts must be a function"] (language/problems (assoc toy :parts []))))
    (is (= [":states must be a function"] (language/problems (assoc toy :states {}))))
    (is (= [] (language/problems (assoc toy :content (fn [_ _] nil)))) "an optional :content function")
    (is (= [":content must be a function"] (language/problems (assoc toy :content "body"))))
    (is (= [":unsupported must be a string"] (language/problems (assoc toy :unsupported :x))))
    (is (seq (language/problems nil))))
  (testing "check raises trees/bad-language"
    (is (= :trees/bad-language (:type (error-of #(language/check (dissoc toy :accepts?))))))
    (is (= :trees/bad-language (:type (error-of #(language/check-all nil)))))
    (is (= :trees/bad-language (:type (error-of #(language/check-all [toy toy])))) "ids are distinct")
    (is (= [] (language/check-all [])))))

(deftest at-most-one-language-reads-unaccepted-locators
  (let [reader (assoc toy :id :reader :reads-unaccepted true)
        other (assoc toy :id :other :reads-unaccepted true)]
    (is (= [] (language/problems reader)))
    (is (= [":reads-unaccepted must be a boolean"] (language/problems (assoc toy :reads-unaccepted "yes"))))
    (is (= [toy reader] (language/check-all [toy reader])))
    (is (= :reader (:id (language/unaccepted-reader [toy reader]))))
    (is (nil? (language/unaccepted-reader [toy])))
    (testing "two of them is trees/bad-language, whatever their order"
      (is (= :trees/bad-language (:type (error-of #(language/check-all [reader other])))))
      (is (= :trees/bad-language (:type (error-of #(language/check-all [other toy reader]))))))))

(deftest the-first-language-that-accepts-a-path-reads-it
  (let [other (assoc toy :id :other :accepts? (constantly true))]
    (is (= :toy (:id (language/accepting [toy other] "a.toy"))))
    (is (= :other (:id (language/accepting [toy other] "a.md"))))
    (is (nil? (language/accepting [toy] "a.md")))
    (is (nil? (language/accepting [] "a.toy")))))

(deftest a-malformed-locator-is-declare-bad-locator
  (let [e (error-of #(language/malformed {:file "d.clj" :line 7} "a.toy" [1 2] "why not"))]
    (is (= :declare/bad-locator (:type e)))
    (is (= {:file "d.clj" :line 7 :path "a.toy"} (select-keys e [:file :line :path])))
    (is (= "d.clj:7: malformed locator of `at` \"a.toy\": why not (got [1 2])" (:message e)))))
