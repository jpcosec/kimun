(ns kimun.face.cli.commands.fields-test
  "Direct tests of `kimun.face.cli.commands.fields`: dispatch aliases, usage errors and the
   target parser reached before any project session opens."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.commands.fields :as fields-cmd]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest dispatch-maps-aliases-and-rejects-unknown
  (is (= #{"get" "show" "set" "create" "update"} (set (keys fields-cmd/commands))))
  (is (= (fields-cmd/commands "get") (fields-cmd/commands "show")))
  (is (= (fields-cmd/commands "set") (fields-cmd/commands "create")))
  (is (= (fields-cmd/commands "set") (fields-cmd/commands "update")))
  (let [e (fields-cmd/dispatch "nope" [] {} {})]
    (is (false? (:ok e)))
    (is (= 6 (:exit e)))
    (is (= "cli/usage" (get-in e [:error :type])))))

(deftest missing-arguments-are-usage-errors
  (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" [] {} {:cwd "/p"}))))
  (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" ["docs/a.md"] {} {:cwd "/p"}))))
  (is (= :cli/usage (err-type #(fields-cmd/dispatch "set" ["docs/a.md" "x"] {} {:cwd "/p"}))))
  (testing "a docs/<path>/<field> target needs both parts"
    (is (= :cli/usage (err-type #(fields-cmd/dispatch "get" ["docs/only"] {} {:cwd "/p"}))))))
