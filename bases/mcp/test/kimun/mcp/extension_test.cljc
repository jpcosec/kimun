(ns kimun.mcp.extension-test
  "Process extensions of `kimun mcp` (owner, 2026-12-15): an extension is an MCP
   server over stdio; its tools are mounted next to kimun's (readOnlyHint kept,
   a colliding name not mounted), calls are forwarded, and a dead extension is
   a typed -32603 while the server keeps serving."
  (:require [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.mcp.extension :as extension]
            [kimun.mcp.mcp :as mcp]))

(def ^:private fixture "bases/mcp/test/kimun/mcp/fixtures/echo_extension.py")

(defn- call [ctx id method params]
  (json/parse-string
   (mcp/handle-line (json/generate-string {"jsonrpc" "2.0" "id" id "method" method "params" params}) ctx)))

(deftest an-extension-mounts-its-tools-and-answers-calls
  (let [e (extension/start! (str "python3 -u " fixture) (set (map :name mcp/tools)) :timeout-ms 10000)
        ctx {:env {} :cwd "." :version "test" :extra-tools (:tools e)}]
    (try
      (is (some? e) "the fixture extension starts")
      (testing "tools/list has the extension's tool, with its readOnlyHint; the colliding one is not mounted"
        (let [tools (get-in (call ctx 1 "tools/list" {}) ["result" "tools"])
              echo (first (filter #(= "echo_upper" (get % "name")) tools))]
          (is (some? echo))
          (is (true? (get-in echo ["annotations" "readOnlyHint"])))
          (is (= 1 (count (filter #(= "kimun_grep" (get % "name")) tools)))
              "kimun_grep stays kimun's own: the extension's copy is not mounted")))
      (testing "tools/call is forwarded and its result returned as is"
        (let [r (call ctx 2 "tools/call" {"name" "echo_upper" "arguments" {"text" "hola"}})]
          (is (= "HOLA" (get-in r ["result" "content" 0 "text"])) (pr-str r))))
      (testing "a dead extension is a typed -32603 and the server keeps serving"
        (process/destroy-tree (get-in e [:ext :proc]))
        @(get-in e [:ext :proc])
        (let [r (call ctx 3 "tools/call" {"name" "echo_upper" "arguments" {"text" "x"}})]
          (is (= -32603 (get-in r ["error" "code"])) (pr-str r))
          (is (= "mcp/extension-failed" (get-in r ["error" "data" "type"]))))
        (is (contains? (call ctx 4 "ping" {}) "result") "the server still answers"))
      (finally (extension/stop! [e])))))

(deftest an-extension-that-does-not-start-mounts-nothing
  (is (nil? (extension/start! "python3 -c pass" #{} :timeout-ms 3000))
      "a process that exits before answering initialize is not mounted"))
