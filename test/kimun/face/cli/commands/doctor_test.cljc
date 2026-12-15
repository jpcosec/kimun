(ns kimun.face.cli.commands.doctor-test
  "Direct tests of `kimun.face.cli.commands.doctor`: dispatch rules, the exit-3 failure on
   errors or --strict + repairable, and the options/cwd it hands to `kimun.ops.doctor`."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.commands.doctor :as doc-cmd]
            [kimun.ops.interface.doctor :as doctor]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest dispatch-rejects-unknown-subcommands-and-positionals
  (is (= :cli/usage (err-type #(doc-cmd/dispatch "nope" [] {} {}))))
  (is (= :cli/usage (err-type #(doc-cmd/dispatch "check" ["extra"] {} {}))))
  (testing "run, check and no subcommand are accepted"
    (with-redefs [doctor/diagnose (fn [_ _] {:summary {:error 0 :repairable 0}})]
      (is (:ok (doc-cmd/dispatch nil [] {} {})))
      (is (:ok (doc-cmd/dispatch "run" [] {} {})))
      (is (:ok (doc-cmd/dispatch "check" [] {} {}))))))

(deftest any-error-fails-with-three
  (with-redefs [doctor/diagnose (fn [_ _] {:summary {:error 1 :repairable 0}
                                           :findings [{:severity "error"}]})]
    (let [e (doc-cmd/dispatch nil [] {} {})]
      (is (false? (:ok e)))
      (is (= "doctor/failed" (get-in e [:error :type])))
      (is (= 3 (:exit e)))
      (is (= 1 (get-in e [:error :data :summary :error]))))))

(deftest strict-fails-on-repairable-but-not-by-default
  (let [rep {:summary {:error 0 :repairable 2} :findings []}]
    (with-redefs [doctor/diagnose (fn [_ _] rep)]
      (is (true? (:ok (doc-cmd/dispatch nil [] {} {}))))
      (let [e (doc-cmd/dispatch nil [] {:strict true} {})]
        (is (false? (:ok e)))
        (is (= 3 (:exit e)))
        (is (= 2 (get-in e [:error :data :summary :repairable]))))
      (testing "--only is not a strictness switch"
        (is (true? (:ok (doc-cmd/dispatch nil [] {:only "repairable"} {}))))))))

(deftest options-and-cwd-reach-diagnose-and-the-answer-is-its-report
  (let [seen (atom nil)
        rep {:ok? true :summary {:error 0 :repairable 0} :findings []}]
    (with-redefs [doctor/diagnose (fn [cwd opts] (reset! seen [cwd opts]) rep)]
      (let [e (doc-cmd/dispatch nil [] {:only "error" :compact true} {:cwd "/proj"})]
        (is (= "/proj" (first @seen)))
        (is (= {:only "error" :compact true} (second @seen)))
        (is (true? (:ok e)))
        (is (= "doctor" (:command e)))
        (is (= rep (:data e))))
      (doc-cmd/dispatch nil [] {} {})
      (is (= "." (first @seen)) "without a cwd the diagnosis runs on `.`"))))
