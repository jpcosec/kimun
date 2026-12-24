(ns kimun.cli.lifecycle-test
  "Direct tests of `kimun.cli.lifecycle/dispatch`: argument validation and the not-running
   status/stop answers, with the socket client stubbed."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.cli.client :as client]
            [kimun.cli.lifecycle :as lifecycle]))

(defn- with-paths [f]
  (with-redefs [client/project-root-fast (fn [_ _] "/p")
                client/runtime-paths (fn [_ _] {:socket "/tmp/r.sock" :lock "/tmp/r.lock"
                                                 :meta "/tmp/r.meta"})]
    (f)))

(deftest positional-arguments-are-cli-usage
  (with-paths
    (fn []
      (let [e (lifecycle/dispatch "status" ["extra"] {} {:cwd "/p" :env {}})]
        (is (false? (:ok e)))
        (is (= 6 (:exit e)))
        (is (= "cli/usage" (get-in e [:error :type]))))
      (let [e (lifecycle/dispatch "stop" ["a" "b"] {} {:cwd "/p" :env {}})]
        (is (= "cli/usage" (get-in e [:error :type])))))))

(deftest status-and-stop-without-a-live-resident-answer-cleanly
  (with-paths
    (fn []
      (with-redefs [client/send-request (fn [_ _] nil)]
        (let [e (lifecycle/dispatch "status" [] {} {:cwd "/p" :env {}})]
          (is (true? (:ok e)))
          (is (= "resident status" (:command e)))
          (is (false? (get-in e [:data :running])))
          (is (= "/p" (get-in e [:data :root]))))
        (let [e (lifecycle/dispatch "stop" [] {} {:cwd "/p" :env {}})]
          (is (true? (:ok e)))
          (is (= "resident stop" (:command e)))
          (is (= {:stopped false :running false :root "/p" :socket "/tmp/r.sock"}
                 (:data e)))))
      (testing "unknown subcommand is cli/usage with the known list"
        (with-redefs [client/send-request (fn [_ _] nil)]
          (let [e (lifecycle/dispatch "nope" [] {} {:cwd "/p" :env {}})]
            (is (= "cli/usage" (get-in e [:error :type])))
            (is (= ["status" "stop" "start"] (get-in e [:error :data :known])))))))))

(deftest a-resident-serves-only-the-semantic-adapter-it-started-with
  (let [sock (fn [env] (:socket (client/runtime-paths (merge {"KIMUN_RESIDENT_DIR" "/tmp/r"} env) "/p")))
        plain (sock {})]
    (is (= plain (sock {"KIMUN_SEMANTIC_PYTHON" "" "OTHER" "x"})) "unset and blank are the same")
    (is (= 3 (count (set [plain (sock {"KIMUN_SEMANTIC_PYTHON" "/a/python"}) (sock {"KIMUN_SEMANTIC_PYTHON" "/b/python"})]))))
    (is (not= plain (sock {"KIMUN_SEMANTIC_ADAPTER" "/bundle/adapters/semantic"})))))
