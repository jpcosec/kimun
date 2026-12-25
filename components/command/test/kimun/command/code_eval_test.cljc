(ns kimun.command.code-eval-test
  "Direct tests of `kimun.command.code-eval/evaluate-payload`: payload shape errors and
   a pure expression evaluated (no subprocess)."
  (:require [clojure.test :refer [deftest is]]
            [kimun.command.code-eval :as code-eval]
            [kimun.test-sdk.interface :as test-sdk]))

(def ^:private sdk (:sdk test-sdk/base))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest evaluate-payload-rejects-a-non-map
  (is (= :code-mode/syntax (err-type #(code-eval/evaluate-payload "not-a-map")))))

(deftest evaluate-payload-returns-an-envelope-for-a-pure-expression
  (let [e (code-eval/evaluate-payload {:code "(+ 1 2)" :cwd "/p" :env {}})]
    (is (true? (:ok e)))
    (is (= "code eval" (:command e)))
    (is (some? (:data e)))))

(deftest every-sdk-function-of-the-catalog-names-the-code-it-loads
  (doseq [k (keys (code-eval/sdk-fns-for {} "." sdk))
          :when (not= :catalog k)
          :let [nss (code-eval/namespaces-for (str "(sdk/" (name k) ")") sdk)]]
    (is (seq nss) (str k))
    (doseq [n nss] (is (nil? (require n)) (str n))))
  (is (= [] (code-eval/namespaces-for "(+ 1 2)" sdk)) "plain code loads nothing more"))
