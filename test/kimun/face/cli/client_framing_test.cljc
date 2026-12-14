(ns kimun.face.cli.client-framing-test
  "`kimun.face.cli.client/write-response!` and `read-response`: the resident's
   output travels raw after a JSON header, whatever its size or characters."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.client :as client])
  (:import [java.io BufferedReader StringReader StringWriter]))

(defn- roundtrip [resp]
  (let [w (StringWriter.)]
    (client/write-response! w resp)
    (client/read-response (BufferedReader. (StringReader. (str w))))))

(deftest responses-roundtrip-whatever-the-output
  (testing "small output with quotes, newlines and non-ASCII (one astral char)"
    (let [resp {:exit 0 :err "" :output "{\n  \"a\" : \"ñ 😀 \\\\ \\\"\"\n}\n" :streamed false}]
      (is (= resp (roundtrip resp)))))
  (testing "an output above the 20 M-char JSON string limit (the deskops declare read)"
    (let [out (apply str (repeat 1600000 "\"key\": \"v\\n\"\n"))
          resp {:exit 0 :err "" :output out}]
      (is (> (count out) 20000000))
      (is (= resp (roundtrip resp)))))
  (testing "no output and an older resident's plain JSON line"
    (is (= {:ok true :pid 1} (roundtrip {:ok true :pid 1})))
    (is (= {:exit 0 :output "x"}
           (client/read-response (BufferedReader. (StringReader. (str (json/generate-string {:exit 0 :output "x"}) "\n"))))))))

(deftest a-resident-that-does-not-know-the-command-is-not-answered-by-it
  ;; The resident serves the code it loaded at start: after `kimun graph` was added, a live
  ;; resident still answered `unknown subcommand` (2026-12-13). That answer is a usage
  ;; failure, computed from argv and the option specs only, so it is never worth forwarding:
  ;; the CLI runs the same argv locally instead.
  (testing "an unknown (sub)command from the resident is a stale-code answer"
    (is (client/stale-usage-answer?
         {:exit 6 :output "{\n \"ok\" : false,\n \"error\" : {\n  \"message\" : \"unknown subcommand `graph cycles`; known: \"\n }\n}"})))
  (testing "other usage failures are forwarded as they are"
    (is (not (client/stale-usage-answer? {:exit 6 :output "{\"error\":{\"type\":\"cli/usage\",\"message\":\"missing FILE\"}}"}))))
  (testing "success, command failures and missing output are not stale answers"
    (is (not (client/stale-usage-answer? {:exit 0 :output "unknown subcommand"})))
    (is (not (client/stale-usage-answer? {:exit 3 :output "unknown subcommand"})))
    (is (not (client/stale-usage-answer? {:exit 6}))))
  (testing "the message the CLI prints says what happened and how to clear it"
    (is (re-find #"older code" client/stale-answer))
    (is (re-find #"kimun resident stop" client/stale-answer))))

(deftest a-residents-own-project-load-is-not-answered-by-it
  ;; 2026-12-14: with a live resident whose session state was stale, `kimun models check`,
  ;; `kimun find x` and `kimun graph export` all exited 3 `graph/bad-object-kind`, while the
  ;; same argv exited 0 / 6 / 0 with `KIMUN_NO_RESIDENT=1`. That error is the resident's own
  ;; project load, so the answer is never worth forwarding: the CLI runs locally instead.
  (testing "a rejected project-load failure is a stale answer"
    (is (client/stale-load-answer?
         {:exit 3 :output "{\n \"ok\" : false,\n \"error\" : {\n  \"type\" : \"graph/bad-object-kind\"\n }\n}"}))
    (is (client/stale-load-answer?
         {:exit 3 :output "{\"error\":{\"type\":\"graph/undeclared-relation\"}}"}))
    (is (client/stale-answer? {:exit 3 :output "\"type\" : \"graph/bad-object-kind\""})))
  (testing "success, usage, missing output and other exit 3s are not load answers"
    (is (not (client/stale-load-answer? {:exit 0 :output "graph/bad-object-kind"})))
    (is (not (client/stale-load-answer? {:exit 6 :output "graph/bad-object-kind"})))
    (is (not (client/stale-load-answer? {:exit 3})))
    (is (not (client/stale-load-answer? {:exit 3 :output "{\"error\":{\"type\":\"models/unknown\"}}"}))))
  (testing "the usage case still is one"
    (is (client/stale-answer? {:exit 6 :output "unknown subcommand `graph cycles`"}))))

(deftest a-resident-that-froze-its-groups-skips-the-groups-it-does-not-have
  ;; `resident` freezes its group map at start (06 §resident): a group added after it started is
  ;; not in its `:groups`. Forwarding it can only cost a round trip and a stale answer, so the
  ;; client skips it and runs locally, without the "could not answer" notice.
  (testing "a local group the resident does not list is skipped"
    (is (client/resident-misses-group? {:ok true :groups ["declare" "eval"]}
                                       ["graph" "cycles"] ["declare" "eval" "graph"])))
  (testing "a group the resident lists is forwarded, and so is an expression"
    (is (not (client/resident-misses-group? {:ok true :groups ["declare" "eval" "graph"]}
                                            ["graph" "cycles"] ["declare" "eval" "graph"])))
    (is (not (client/resident-misses-group? {:ok true :groups ["declare" "eval"]}
                                            ["(inc 1)"] ["declare" "eval" "graph"]))))
  (testing "a governed plugin (not a local group) and a ping without :groups skip nothing"
    (is (not (client/resident-misses-group? {:ok true :groups ["declare"]}
                                            ["my-plugin" "list"] ["declare" "graph"])))
    (is (not (client/resident-misses-group? {:ok true :pid 1} ["graph" "cycles"]
                                            ["declare" "graph"])))
    (is (not (client/resident-misses-group? {:ok true :groups ["declare"]}
                                            ["graph" "cycles"] nil)))))
