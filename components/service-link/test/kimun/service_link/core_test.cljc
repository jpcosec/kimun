(ns kimun.service-link.core-test
  "The framing of a response (its output travels raw after a JSON header, whatever its
   size or characters) and the identity of a build."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service-link.interface :as link]
            [kimun.service-link.core :as core])
  (:import [java.io BufferedReader ByteArrayOutputStream StringReader]
           [java.nio.channels Channels]))

(defn- roundtrip [resp]
  (let [out (ByteArrayOutputStream.)]
    (link/write-response! (Channels/newChannel out) resp)
    (core/read-response (BufferedReader. (StringReader. (.toString out "UTF-8"))))))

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
           (core/read-response (BufferedReader. (StringReader. (str (json/generate-string {:exit 0 :output "x"}) "\n"))))))))

(deftest the-parts-of-a-response-arrive-before-its-closing
  (let [out (ByteArrayOutputStream.)
        ch (Channels/newChannel out)
        seen (atom [])]
    (link/write-response! ch {:part "out" :output "uno ñ\n"})
    (link/write-response! ch {:part "err" :output "dos\n"})
    (link/write-response! ch {:exit 0 :output ""})
    (is (= {:exit 0 :output ""}
           (core/read-response (BufferedReader. (StringReader. (.toString out "UTF-8")))
                               (fn [part text] (swap! seen conj [part text])))))
    (is (= [["out" "uno ñ\n"] ["err" "dos\n"]] @seen))))

(deftest a-checkout-is-identified-by-its-sources
  (is (re-matches #"[0-9a-f]{64}" (link/build-id)))
  (is (= (link/build-id) (link/build-id))))

(deftest a-checkout-launches-the-service-on-the-jvm
  (let [cmd (link/service-command ["--root" "/p"] (into {} (System/getenv)))]
    (is (str/ends-with? (first cmd) "java"))
    (is (= ["-m" "kimun.service.core" "--root" "/p"] (vec (take-last 4 cmd))))))

(defn- failure-type [env]
  (try (core/java-executable env) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest there-is-no-service-without-java
  (is (= :resident/no-java (failure-type {"JAVA_HOME" "/nonexistent"})))
  (is (= :resident/no-java (failure-type {"PATH" "/nonexistent"}))))

(deftest sha256-is-the-one-of-the-utf-8-bytes
  (is (= "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855" (link/sha256-str "")))
  (is (str/starts-with? (link/sha256-str "ñ") "024b")))
