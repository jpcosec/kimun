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
  (testing "the message the CLI prints says what happened"
    (is (re-find #"older code" client/stale-answer))))
