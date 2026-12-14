(ns kimun.face.cli.commands.code-test
  "Direct tests of `kimun.face.cli.commands.code`: catalog envelope, dispatch failures and
   eval arity validation without spawning a worker."
  (:require [clojure.test :refer [deftest is]]
            [kimun.face.cli.commands.code :as code-cmd]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest catalog-answers-the-sdk-catalog-and-takes-no-args
  (let [e (code-cmd/dispatch "catalog" [] {} {})]
    (is (true? (:ok e)))
    (is (= "code catalog" (:command e)))
    (is (some? (:data e))))
  (is (= :cli/usage (err-type #(code-cmd/dispatch "catalog" ["extra"] {} {})))))

(deftest dispatch-and-eval-arity-are-cli-usage
  (is (= :cli/usage (err-type #(code-cmd/dispatch "nope" [] {} {}))))
  (is (= :cli/usage (err-type #(code-cmd/dispatch nil [] {} {}))))
  (is (= :cli/usage (err-type #(code-cmd/dispatch "eval" [] {} {}))))
  (is (= :cli/usage (err-type #(code-cmd/dispatch "eval" ["a" "b"] {} {})))))
