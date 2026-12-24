(ns kimun.capabilities.catalog-test
  "A `CapabilityProvider` plug-in shows up in MCP without editing `mcp.cljc`
   (T7, D5, D8), with the read-only write guard."
  (:require [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.contract.interface :as contracts]
            [kimun.mcp.mcp :as mcp]))

(defn- provider
  "A `CapabilityProvider` over `caps`, answering each call with its function in `handlers`."
  [caps handlers]
  (reify contracts/CapabilityProvider
    (provider-capabilities [_] caps)
    (invoke-capability [_ cap-name args ctx] ((get handlers cap-name) args ctx))))

(deftest dynamic-plugin-appears-in-mcp-without-editing-mcp-test
  (let [plugin (provider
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
