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
