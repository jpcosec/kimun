(ns kimun.service-link.core-test
  "The framing of a response (its output travels raw after a JSON header, whatever its
   size or characters) and the identity of a build."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.service-link.interface :as link])
  (:import [java.io BufferedReader StringReader StringWriter]))

(defn- roundtrip [resp]
  (let [w (StringWriter.)]
    (link/write-response! w resp)
    (link/read-response (BufferedReader. (StringReader. (str w))))))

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
           (link/read-response (BufferedReader. (StringReader. (str (json/generate-string {:exit 0 :output "x"}) "\n"))))))))

(deftest a-checkout-is-identified-by-its-sources
  (is (re-matches #"[0-9a-f]{64}" (link/build-id)))
  (is (= (link/build-id) (link/build-id))))

(deftest a-checkout-launches-the-service-on-the-jvm
  (let [cmd (link/service-command ["--root" "/p"])]
    (is (= "java" (first cmd)))
    (is (= ["-m" "kimun.service.core" "--root" "/p"] (vec (take-last 4 cmd))))))
