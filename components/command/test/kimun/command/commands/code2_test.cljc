(ns kimun.command.commands.code2-test
  "Direct tests of the `kimun code` command namespace (`kimun.command.commands.code`): the
   `catalog` envelope, the usage errors it raises, and `eval` in the isolated read-only worker
   (a value, a timeout and the worker's own failure envelope)."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.code :as cmd]
            [kimun.test-util.interface :as ktu]))

(defn- ctx
  ([] (ctx {}))
  ([env] {:cwd (ktu/temp-dir "kimun-code-cmd-") :env env}))

(defn- err-of [f] (try (f) nil (catch Exception e (:type (ex-data e)))))

(deftest dispatch-and-usage-errors
  (let [c (ctx)]
    (testing "an unknown subcommand is a usage error naming the known ones"
      (let [e (try (cmd/dispatch "nope" [] {} c) nil (catch Exception e e))]
        (is (= :cli/usage (:type (ex-data e))))
        (is (= ["catalog" "eval"] (:known (ex-data e))))
        (is (str/includes? (ex-message e) "unknown `code` command: nope"))))
    (testing "no subcommand names (none)"
      (let [e (try (cmd/dispatch nil [] {} c) nil (catch Exception e e))]
        (is (= :cli/usage (:type (ex-data e))))
        (is (str/includes? (ex-message e) "(none)"))))
    (testing "`catalog` takes no positional arguments"
      (is (= :cli/usage (err-of #(cmd/dispatch "catalog" ["x"] {} c)))))
    (testing "`eval` needs exactly one CODE expression"
      (is (= :cli/usage (err-of #(cmd/dispatch "eval" [] {} c))))
      (is (= :cli/usage (err-of #(cmd/dispatch "eval" ["a" "b"] {} c)))))
    (testing "a bad KIMUN_CODE_MODE_TIMEOUT_MS is a usage error"
      (is (= :cli/usage (err-of #(cmd/dispatch "eval" ["(+ 1 2)"] {} (ctx {"KIMUN_CODE_MODE_TIMEOUT_MS" "0"})))))
      (is (= :cli/usage (err-of #(cmd/dispatch "eval" ["(+ 1 2)"] {} (ctx {"KIMUN_CODE_MODE_TIMEOUT_MS" "soon"}))))))))

(deftest catalog-answers-the-read-only-sdk-catalog
  (let [e (cmd/dispatch "catalog" [] {} (ctx))]
    (is (true? (:ok e)))
    (is (= "code catalog" (:command e)))
    (is (seq (get-in e [:data :functions])) "the catalog lists the sdk functions")
    (is (some #(= "sdk/read" (:name %)) (get-in e [:data :functions])) "the catalog names each function with its signature")))

(deftest eval-runs-in-the-isolated-worker
  (let [c (ctx)]
    (testing "a value comes back in the worker's envelope"
      (let [e (cmd/dispatch "eval" ["(+ 1 2)"] {} c)]
        (is (true? (:ok e)) (pr-str e))
        (is (= "code eval" (:command e)))
        (is (= 3 (get-in e [:data :result])))
        (is (= "kimun.code" (get-in e [:data :ns])) "the worker says which namespace it evaluated in")))
    (testing "the worker is isolated: host functions are not there"
      (let [e (cmd/dispatch "eval" ["(slurp \"/etc/hostname\")"] {} c)]
        (is (false? (:ok e)))
        (is (= "code-mode/eval" (get-in e [:error :type])))
        (is (= 3 (:exit e)))))
    (testing "an expression over the timeout is terminated with :code-mode/timeout"
      (let [e (cmd/dispatch "eval" ["(loop [] (recur))"] {} (ctx {"KIMUN_CODE_MODE_TIMEOUT_MS" "300"}))]
        (is (false? (:ok e)))
        (is (= "code-mode/timeout" (get-in e [:error :type])))
        (is (= 300 (get-in e [:error :data :timeout-ms])))
        (is (= 3 (:exit e)))))))
