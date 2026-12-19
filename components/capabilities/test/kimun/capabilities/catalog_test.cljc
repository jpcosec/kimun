(ns kimun.capabilities.catalog-test
  "Unified `CapabilityProvider` catalog tests (T7, D5, D8): contract conformance,
   dynamic plug-in exposure across MCP and Code Mode without editing `mcp.cljc`,
   and read-only write-guard enforcement."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.capabilities.interface :as catalog]
            [kimun.code-mode.code-mode :as code-mode]
            [kimun.mcp.mcp :as mcp]
            [kimun.ops.sdk.catalog :as sdk-catalog]
            [kimun.pkg.interface.contracts :as pkg-contracts]
            [kimun.ports.interface.contracts :as port-contracts]))

(deftest default-catalog-conforms-to-capability-provider-test
  (let [prov (catalog/make-catalog-provider sdk-catalog/entries {})
        res (pkg-contracts/check-capability-provider-contract prov)]
    (is (true? (:ok res)) (pr-str res))
    (is (empty? (:failures res)))
    (is (>= (count (port-contracts/provider-capabilities prov)) 30))))

(deftest dynamic-plugin-appears-in-mcp-and-code-mode-without-editing-mcp-test
  (let [plugin (catalog/make-catalog-provider
                [{:name "demo_ping"
                  :doc "Read-only ping capability"
                  :read-only? true
                  :effect :read
                  :input-schema [:map {:closed? true} [:msg :non-blank-string]]}
                 {:name "demo_write"
                  :doc "Mutating demo capability"
                  :read-only? false
                  :effect :write
                  :input-schema [:map {:closed? true} [:path :non-blank-string]]}]
                {"demo_ping" (fn [args _] {:pong (get args "msg")})
                 "demo_write" (fn [args _] {:wrote (get args "path")})})
        ctx {:providers [plugin] :version "test"}
        list-resp (mcp/handle-message {"jsonrpc" "2.0" "id" 1 "method" "tools/list" "params" {}} ctx)
        listed-tools (get-in list-resp ["result" "tools"])
        by-name (into {} (map (juxt :name identity) listed-tools))]
    (testing "existing MCP tools remain intact"
      (is (contains? by-name "kimun_declare_read"))
      (is (contains? by-name "kimun_code_eval"))
      (is (contains? by-name "kimun_eval_write")))

    (testing "plug-in tools appear in MCP with derived JSON Schema"
      (is (contains? by-name "demo_ping"))
      (is (contains? by-name "demo_write"))
      (is (= ["msg"] (get-in (by-name "demo_ping") [:inputSchema :required])))
      (is (true? (get-in (by-name "demo_ping") [:annotations :readOnlyHint])))
      (is (false? (get-in (by-name "demo_write") [:annotations :readOnlyHint]))))

    (testing "Code Mode catalog includes only read-only plugin capabilities (D5)"
      (let [cm (code-mode/catalog-with-entries (catalog/provider->code-mode-entries plugin))
            cm-names (set (map :name (:functions cm)))]
        (is (contains? cm-names "sdk/demo_ping"))
        (is (not (contains? cm-names "sdk/demo_write")))))

    (testing "read-only MCP call invokes plugin and write call is blocked when :read-only? true"
      (let [ping-res (mcp/handle-message
                      {"jsonrpc" "2.0" "id" 2 "method" "tools/call"
                       "params" {"name" "demo_ping" "arguments" {"msg" "hola"}}}
                      (assoc ctx :read-only? true))
            txt (get-in ping-res ["result" "content" 0 "text"])]
        (is (= {"pong" "hola"} (json/parse-string txt))))
      (let [blocked (mcp/handle-message
                     {"jsonrpc" "2.0" "id" 3 "method" "tools/call"
                      "params" {"name" "demo_write" "arguments" {"path" "a.md"}}}
                     (assoc ctx :read-only? true))]
        (is (contains? blocked "error"))
        (is (= -32602 (get-in blocked ["error" "code"])))))))
