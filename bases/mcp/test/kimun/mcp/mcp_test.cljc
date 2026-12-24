(ns kimun.mcp.mcp-test
  "`kimun mcp` (docs/v2/06, section `mcp`): the pure handler of `kimun.face.mcp`
   (methods, errors, the tool table and its argv) and the real process over stdio."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.command.interface :as command]
            [kimun.mcp.mcp :as mcp]
            [kimun.test-util.interface :as ktu]))

(def ^:private runner
  "What `kimun.command.interface/run` answers while a test of this namespace runs."
  (atom nil))

(use-fixtures :each
  (fn [t]
    (with-redefs [command/run (fn [argv env cwd _base] (@runner argv env cwd))]
      (t))))

(defn- ctx-with
  "A ctx whose commands record their argv in the returned atom and answer `envelope`."
  [envelope]
  (let [calls (atom [])]
    (reset! runner (fn [argv env cwd] (swap! calls conj {:argv argv :env env :cwd cwd}) {:envelope envelope}))
    [calls {:env {"E" "1"} :cwd "/work" :version "9.9"}]))

(defn- ask [ctx msg] (some-> (mcp/handle-line (json/generate-string msg) ctx) json/parse-string))

(def ok-envelope {:ok true :command "x" :data {:a 1}})

(deftest methods-and-ids
  (let [[_ ctx] (ctx-with ok-envelope)]
    (testing "initialize echoes a known protocol version, else gives the default; ids keep their type"
      (let [r (ask ctx {"jsonrpc" "2.0" "id" 7 "method" "initialize" "params" {"protocolVersion" "2025-03-26"}})]
        (is (= 7 (get r "id")))
        (is (= {"protocolVersion" "2025-03-26" "capabilities" {"tools" {}}
                "serverInfo" {"name" "kimun" "version" "9.9"}}
               (get r "result"))))
      (let [r (ask ctx {"jsonrpc" "2.0" "id" "s" "method" "initialize" "params" {"protocolVersion" "1999-01-01"}})]
        (is (= "s" (get r "id")))
        (is (= "2024-11-05" (get-in r ["result" "protocolVersion"])))))
    (testing "ping"
      (is (= {} (get (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "ping"}) "result"))))
    (testing "a notification is never answered, known or unknown, with or without params"
      (is (nil? (mcp/handle-line "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}" ctx)))
      (is (nil? (mcp/handle-line "{\"jsonrpc\":\"2.0\",\"method\":\"nope\"}" ctx)))
      (is (nil? (mcp/handle-line "{\"jsonrpc\":\"2.0\",\"method\":\"tools/call\",\"params\":{\"name\":\"zz\"}}" ctx))))
    (testing "errors"
      (is (= -32601 (get-in (ask ctx {"jsonrpc" "2.0" "id" 2 "method" "resources/list"}) ["error" "code"])))
      (let [r (json/parse-string (mcp/handle-line "{not json" ctx))]
        (is (= -32700 (get-in r ["error" "code"])))
        (is (contains? r "id") "id is null, present")
        (is (nil? (get r "id"))))
      (is (= -32602 (get-in (ask ctx {"jsonrpc" "2.0" "id" 3 "method" "tools/call"}) ["error" "code"]))))))

(deftest the-tool-table-is-listed-with-valid-schemas
  (let [[_ ctx] (ctx-with ok-envelope)
        listed (get-in (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/list"}) ["result" "tools"])]
    (is (= ["kimun_declare_read" "kimun_declare_anchors" "kimun_declare_terms" "kimun_declare_about"
            "kimun_declare_members" "kimun_changed" "kimun_seen" "kimun_health"
            "kimun_declare_preview" "kimun_code_catalog" "kimun_code_eval"
            "kimun_declare_generate_check" "kimun_declare_generate" "kimun_declare_add"
            "kimun_declare_remove" "kimun_edit_file"
            "kimun_history_list" "kimun_history_show" "kimun_history_revert"
            "kimun_eval" "kimun_eval_write" "kimun_sexpr_catalog"
            "kimun_plugins_list" "kimun_types_list" "kimun_types_check" "kimun_types_compact"
            "kimun_models_list" "kimun_models_show"
            "kimun_models_remove_field" "kimun_models_add_field" "kimun_models_check"
            "kimun_graph_data" "kimun_graph_node" "kimun_graph_neighbors"
            "kimun_graph_descendants" "kimun_graph_export" "kimun_graph_parent" "kimun_graph_roots" "kimun_graph_find" "kimun_graph_cycles"
            "kimun_graph_path" "kimun_graph_order" "kimun_graph_components" "kimun_grep" "kimun_search" "kimun_graph_similar"]
           (mapv #(get % "name") listed)))
    (doseq [t listed]
      (is (string? (get t "description")))
      (is (= "object" (get-in t ["inputSchema" "type"])))
      (is (map? (get-in t ["inputSchema" "properties"])))
      (is (every? (set (keys (get-in t ["inputSchema" "properties"]))) (get-in t ["inputSchema" "required"])))
      (is (= (not (#{"kimun_declare_add" "kimun_declare_remove" "kimun_declare_generate" "kimun_history_revert" "kimun_edit_file" "kimun_eval_write"
                    "kimun_models_add_field" "kimun_models_remove_field"}
                   (get t "name")))
             (get-in t ["annotations" "readOnlyHint"]))
          "only the writers are not read-only (declare add/generate, eval_write, models add/remove-field)"))))

(deftest each-tool-builds-its-argv
  (let [cases [["kimun_declare_read" {} ["declare" "read"]]
               ["kimun_declare_read" {"files" ["a.clj" "b.clj"]} ["declare" "read" "a.clj" "b.clj"]]
               ["kimun_declare_read" {"declared_only" true "files" ["a.clj"]} ["declare" "read" "a.clj" "--declared-only"]]
               ["kimun_declare_read" {"declared_only" false} ["declare" "read"]]
               ["kimun_declare_anchors" {"since" "abc"} ["declare" "anchors" "--since" "abc"]]
               ["kimun_declare_anchors" {} ["declare" "anchors"]]
               ["kimun_declare_terms" {} ["declare" "terms"]]
               ["kimun_declare_about" {"term" "UI.view" "exact" true} ["declare" "about" "UI.view" "--exact"]]
               ["kimun_declare_about" {"term" "UI" "exact" false "files" ["a.clj"]} ["declare" "about" "UI" "a.clj"]]
               ["kimun_declare_about" {"path" "src/x.clj"} ["declare" "about" "--path" "src/x.clj"]]
               ["kimun_declare_about" {"proposition" "deadbeef"} ["declare" "about" "--proposition" "deadbeef"]]
               ["kimun_declare_members" {"pattern" "src/**"} ["declare" "members" "src/**"]]
               ["kimun_changed" {"since" "HEAD~1"} ["stores" "changed" "--since" "HEAD~1"]]
               ["kimun_changed" {} ["stores" "changed"]]
               ["kimun_seen" {} ["stores" "seen"]]
               ["kimun_health" {} ["stores" "health"]]
               ["kimun_declare_preview" {} ["declare" "preview"]]
               ["kimun_declare_preview" {"paths" []} ["declare" "preview"]]
               ["kimun_declare_preview" {"paths" ["docs/a.md" "docs/b.md"]} ["declare" "preview" "docs/a.md" "docs/b.md"]]
               ["kimun_code_catalog" {} ["code" "catalog"]]
               ["kimun_code_eval" {"code" "(->> [1 2 3] (map inc))"} ["code" "eval" "--" "(->> [1 2 3] (map inc))"]]
               ["kimun_declare_generate_check" {} ["declare" "generate" "--check"]]
               ["kimun_declare_generate" {} ["declare" "generate"]]
               ["kimun_declare_add" {"to" "k/a.clj" "form" "(isa x Y)"} ["declare" "add" "--to" "k/a.clj" "(isa x Y)" "--entry" "mcp"]]
               ["kimun_declare_add" {"to" "k/a.clj" "form" "(isa x Y)" "context" "p.a"}
                ["declare" "add" "--to" "k/a.clj" "(isa x Y)" "--entry" "mcp" "--context" "p.a"]]
               ["kimun_declare_add" {"to" "k/a.clj" "form" "(isa x Y)" "by" "Ana"}
                ["declare" "add" "--to" "k/a.clj" "(isa x Y)" "--entry" "mcp" "--by" "Ana"]]
               ["kimun_declare_remove" {"to" "k/a.clj" "form" "(isa x Y)"}
                ["declare" "remove" "--to" "k/a.clj" "(isa x Y)"]]
               ["kimun_eval" {"code" "(summary)"} ["eval" "--read-only" "--" "(summary)"]]
               ["kimun_eval_write" {"code" "(assert-prop r a b)"} ["eval" "--" "(assert-prop r a b)"]]
               ["kimun_sexpr_catalog" {} ["eval" "--read-only" "--" "(sdk-catalog)"]]
               ["kimun_plugins_list" {} ["plugins" "list"]]
               ["kimun_types_list" {} ["types" "list"]]
               ["kimun_types_check" {} ["types" "check"]]
               ["kimun_types_compact" {"paths" ["README.md"]} ["types" "compact" "README.md"]]
               ["kimun_models_list" {} ["models" "list"]]
               ["kimun_models_add_field" {"name" "NoteDoc" "term" "note.model/summary" "key" "summary" "placement" "section" "title" "Summary"}
                ["models" "add-field" "NoteDoc" "note.model/summary" "--key" "summary" "--placement" "section" "--title" "Summary"]]
               ["kimun_models_remove_field" {"name" "NoteDoc" "term" "note.model/tags"}
                ["models" "remove-field" "NoteDoc" "note.model/tags"]]
               ["kimun_models_check" {} ["models" "check"]]
               ["kimun_models_check" {"name" "TaskDoc"} ["models" "check" "TaskDoc"]]
               ["kimun_models_show" {"name" "TaskDoc"} ["models" "show" "TaskDoc"]]
               ["kimun_graph_data" {} ["graph" "data"]]
               ["kimun_graph_data" {"relation" "desk/isa" "kind" "term" "limit" 10}
                ["graph" "data" "--relation" "desk/isa" "--kind" "term" "--limit" "10"]]
               ["kimun_graph_node" {"node" "desk/isa"} ["graph" "node" "desk/isa"]]
               ["kimun_graph_neighbors" {"node" "desk/isa"} ["graph" "neighbors" "desk/isa"]]
               ["kimun_graph_neighbors" {"node" "desk/isa" "relation" "desk/isa"}
                ["graph" "neighbors" "desk/isa" "--relation" "desk/isa"]]
               ["kimun_graph_descendants" {"node" "A" "relation" "vocab.rdfs/subClassOf"}
                ["graph" "descendants" "A" "--relation" "vocab.rdfs/subClassOf"]]
               ["kimun_graph_cycles" {} ["graph" "cycles"]]
               ["kimun_graph_cycles" {"relation" "desk/isa" "limit" 5}
                ["graph" "cycles" "--relation" "desk/isa" "--limit" "5"]]
               ["kimun_graph_export" {} ["graph" "export"]]
               ["kimun_graph_export" {"relation" "desk/isa"} ["graph" "export" "--relation" "desk/isa"]]
               ["kimun_graph_parent" {"node" "A" "relation" "vocab.rdfs/subClassOf"}
                ["graph" "parent" "A" "--relation" "vocab.rdfs/subClassOf"]]
               ["kimun_graph_roots" {"relation" "vocab.rdfs/subClassOf"}
                ["graph" "roots" "--relation" "vocab.rdfs/subClassOf"]]
               ["kimun_graph_find" {"text" "desk"} ["graph" "find" "desk"]]
               ["kimun_graph_find" {"text" "desk" "kind" "term" "limit" 3}
                ["graph" "find" "desk" "--kind" "term" "--limit" "3"]]
               ["kimun_graph_path" {"from" "a" "to" "c"} ["graph" "path" "a" "c"]]
               ["kimun_graph_path" {"from" "c" "to" "a" "relation" "desk/isa" "directed" true}
                ["graph" "path" "c" "a" "--relation" "desk/isa" "--directed"]]
               ["kimun_graph_order" {"relation" "desk/isa"} ["graph" "order" "--relation" "desk/isa"]]
               ["kimun_graph_components" {} ["graph" "components"]]
               ["kimun_edit_file" {"path" "a.md" "edits" "[{:old \"x\" :new \"y\"}]" "expected_hash" "abc" "actor" "alice"}
                ["edit" "a.md" "--edits" "[{:old \"x\" :new \"y\"}]" "--expected-hash" "abc" "--actor" "alice"]]
               ["kimun_grep" {"pattern" "nee+dle"} ["grep" "--" "nee+dle"]]
               ["kimun_grep" {"pattern" "-x" "glob" ["src/**" "*.md"] "literal" true "ignore_case" true "context" 2 "limit" 5}
                ["grep" "--glob" "src/**" "--glob" "*.md" "--literal" "--ignore-case" "--context" "2" "--limit" "5" "--" "-x"]]
               ["kimun_graph_similar" {"node" "a" "relation" "desk/isa" "limit" 5}
                ["graph" "similar" "a" "--relation" "desk/isa" "--limit" "5"]]]]
    (doseq [[tool args argv] cases]
      (let [[calls ctx] (ctx-with ok-envelope)
            r (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/call" "params" {"name" tool "arguments" args}})]
        (is (= [{:argv argv :env {"E" "1"} :cwd "/work"}] @calls) (str tool " " args))
        (is (false? (get-in r ["result" "isError"])))
        (is (= ok-envelope (-> r (get-in ["result" "content" 0 "text"]) (json/parse-string true)))
            "the envelope as it is, in a text content")
        (is (= "text" (get-in r ["result" "content" 0 "type"])))))))

(deftest a-failed-command-is-an-error-result-not-a-protocol-error
  (let [failed {:ok false :command "declare read" :error {:type "declare/missing" :message "nf"} :exit 3}
        [_ ctx] (ctx-with failed)
        r (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/call" "params" {"name" "kimun_declare_read" "arguments" {}}})]
    (is (nil? (get r "error")))
    (is (true? (get-in r ["result" "isError"])))
    (is (= "declare/missing" (get-in (json/parse-string (get-in r ["result" "content" 0 "text"])) ["error" "type"])))))

(deftest invalid-calls-never-reach-the-cli
  (let [[calls ctx] (ctx-with ok-envelope)
        code (fn [name args]
               (get-in (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/call" "params" {"name" name "arguments" args}})
                       ["error" "code"]))]
    (is (= -32602 (code "stores_check" {})) "a command outside the table")
    (is (= -32602 (code "stores check" {})) "a CLI command line is not a tool name")
    (is (= -32602 (code "declare read" {})) "nor is declare read")
    (is (= -32602 (code "kimun_health" {"argv" ["docs" "delete"]})) "an argument outside the schema")
    (is (= -32602 (code "kimun_declare_members" {})) "a missing required argument")
    (is (= -32602 (code "kimun_declare_read" {"files" "a.clj"})) "a wrong type")
    (is (= -32602 (code "kimun_declare_preview" {"paths" "docs/a.md"})) "paths wrong type")
    (is (= -32602 (code "kimun_declare_preview" {"extra" 1})) "unknown argument on preview")
    (is (= -32602 (code "kimun_declare_about" {})) "neither term nor path")
    (is (= -32602 (code "kimun_declare_about" {"term" "a" "path" "b"})) "both term and path")
    (is (= -32602 (code "kimun_declare_read" [])) "arguments not an object")
    (testing "a value that starts with - is never an option for the CLI"
      (doseq [[name args] [["kimun_declare_about" {"term" "--path"}]
                           ["kimun_declare_read" {"files" ["--since" "x"]}]
                           ["kimun_declare_add" {"to" "--context" "form" "(isa x Y)"}]
                           ["kimun_declare_add" {"to" "a.clj" "form" "-x"}]
                           ["kimun_declare_anchors" {"since" "--full"}]
                           ["kimun_declare_terms" {"files" ["-h"]}]
                           ["kimun_declare_about" {"path" "--exact"}]
                           ["kimun_declare_members" {"pattern" "--help"}]
                           ["kimun_declare_preview" {"paths" ["--help"]}]
                           ["kimun_changed" {"since" "-1"}]]]
        (let [r (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/call" "params" {"name" name "arguments" args}})]
          (is (= -32602 (get-in r ["error" "code"])) (str name args))
          (is (str/includes? (get-in r ["error" "message"]) "starts with `-`")))))
    (is (empty? @calls))))

;; ------------------------------------------------------------ the real process

(defn- exchange
  "Runs `bin/kimun mcp` in `dir`, writes `lines` to stdin, closes it; `{:out :err :exit}`."
  [dir lines]
  (ktu/with-service-dir
   (fn [rdir]
     (let [bin (str (fs/absolutize "bin/kimun"))
           p (process/process {:dir dir :in (str (str/join "\n" lines) "\n") :out :string :err :string
                               :extra-env {"USER" "tester" "KIMUN_RESIDENT_DIR" rdir}} bin "mcp")
           r @p]
       {:out (:out r) :err (:err r) :exit (:exit r)}))))

(deftest the-process-speaks-json-rpc-over-stdio
  (let [dir (ktu/temp-dir "kimun-mcp-")
        file (str (fs/path dir "kimun" "a.clj"))
        _ (fs/create-dirs (fs/path dir "kimun"))
        _ (spit file "(ns p.a)\n(relation isa \"d\")\n(isa x Y)\n(generated \"docs/out.md\" (fn [ask] (str \"# Out\\n\" (count ((:about ask) 'Y)) \"\\n\")))\n")
        call (fn [id name args] (json/generate-string {"jsonrpc" "2.0" "id" id "method" "tools/call" "params" {"name" name "arguments" args}}))
        before (slurp file)
        reads (exchange dir [(json/generate-string {"jsonrpc" "2.0" "id" 1 "method" "initialize" "params" {"protocolVersion" "2024-11-05"}})
                             "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"
                             "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}"
                             (call 3 "kimun_declare_read" {})
                             (call 4 "kimun_declare_preview" {})
                             (call 5 "kimun_declare_preview" {"paths" ["docs/out.md"]})
                             (call 6 "kimun_declare_preview" {"paths" ["docs/missing.md"]})])
        lines (str/split-lines (:out reads))
        resp (mapv json/parse-string lines)
        preview-tool (first (filter #(= "kimun_declare_preview" (get % "name")) (get-in resp [1 "result" "tools"])))]
    (is (= 0 (:exit reads)))
    (is (= [1 2 3 4 5 6] (mapv #(get % "id") resp)) "one line per request, none for the notification, nothing else")
    (is (= 46 (count (get-in resp [1 "result" "tools"]))))
    (is (true? (get-in preview-tool ["annotations" "readOnlyHint"])))
    (is (= {"files" 1 "relations" 1 "propositions" 1}
           (-> (get-in resp [2 "result" "content" 0 "text"]) json/parse-string (get-in ["data" "summary"]))))
    (doseq [idx [3 4]]
      (let [r (nth resp idx)
            env (-> (get-in r ["result" "content" 0 "text"]) json/parse-string)]
        (is (false? (get-in r ["result" "isError"])))
        (is (= "declare preview" (get env "command")))
        (is (= [{"path" "docs/out.md" "text" "# Out\n1\n" "bytes" 8 "declared-at" {"file" "kimun/a.clj" "line" 4}
                 "projection" {"rules" "receta anónima en kimun/a.clj:4" "conserves" "part"
                               "check" "origin-per-block" "lost" {"blocks-without-origin" 1}}}]
               (get-in env ["data" "files"])))
        (is (= {"files" 1 "bytes" 8} (get-in env ["data" "summary"])))))
    (let [missing (nth resp 5)
          env (-> (get-in missing ["result" "content" 0 "text"]) json/parse-string)]
      (is (true? (get-in missing ["result" "isError"])))
      (is (= "declare/unknown-generated" (get-in env ["error" "type"]))))
    (is (not (fs/exists? (fs/path dir "docs" "out.md"))) "preview wrote nothing to disk")
    (is (= before (slurp file)) "reading changed nothing")
    (let [added (exchange dir [(call 7 "kimun_declare_add" {"to" "kimun/a.clj" "form" "(isa z Y)" "by" "Mcp Autor"})])
          r (json/parse-string (first (str/split-lines (:out added))))]
      (is (= 0 (:exit added)))
      (is (= 1 (count (str/split-lines (:out added)))))
      (is (false? (get-in r ["result" "isError"])))
      (is (str/includes? (slurp file) "(isa z Y)") "add wrote")
      (is (re-find #"\^\{:by \"Mcp Autor\" :at \"[^\"]+\"\} \(isa z Y\)" (slurp file)) "signed by the author it was given"))))

(deftest a-number-argument-is-a-number
  ;; `limit` is the first numeric argument of the tool table (the graph tools, 2026-12-13): the
  ;; schema validator knew string, boolean and array only, so a JSON integer was "the wrong type".
  (let [[calls ctx] (ctx-with ok-envelope)
        r (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/call"
                    "params" {"name" "kimun_graph_data" "arguments" {"limit" 25}}})]
    (is (= ["graph" "data" "--limit" "25"] (:argv (first @calls))) (pr-str r))
    (is (false? (get-in r ["result" "isError"]))))
  (testing "a string where the schema says integer is still rejected"
    (let [[calls ctx] (ctx-with ok-envelope)
          r (ask ctx {"jsonrpc" "2.0" "id" 1 "method" "tools/call"
                      "params" {"name" "kimun_graph_data" "arguments" {"limit" "25"}}})]
      (is (empty? @calls))
      (is (str/includes? (pr-str r) "wrong type") (pr-str r)))))

(deftest the-tool-table-in-the-docs-is-the-tool-table-of-the-code
  ;; `docs/v2/06 §mcp` is the only map of the MCP surface. Once it announced a tool that did not
  ;; exist (`kimun_models_remove_field`, 2026-12-14); the table and `m/tools` are compared both ways.
  (let [doc (slurp "docs/v2/06-superficies-y-cli.md")
        in-doc (set (map second (re-seq #"\| `(kimun_[a-z_]+)`" doc)))
        tools (set (map :name mcp/tools))]
    (is (seq tools))
    (is (= [] (vec (sort (remove tools in-doc))))
        "a tool the doc names and the code does not have")
    (is (= [] (vec (sort (remove in-doc tools))))
        "a tool the code has and the doc does not name")
    (let [stated (some-> (re-find #"\*\*(\d+)\*\* herramientas" doc) second parse-long)]
      (is (= (count mcp/tools) stated)
          "the count `06 §mcp` states is the size of the tool table"))))
