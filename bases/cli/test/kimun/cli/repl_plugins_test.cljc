(ns kimun.cli.repl-plugins-test
  "End-to-end tests for the declarative plugin CLI, direct S-expression `'(...)'`
   and `eval` execution, stateful `kimun repl`, `plugins list|show`, `types list|check|compact`,
   governed CLI + dynamic MCP plugin tools, and HTTP `/plugins`, `/types/check`,
   `/db/summary`, and `POST /db/query` endpoints."
  (:require [babashka.fs :as fs]
            [babashka.http-client :as http]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.service.sdk :as service-sdk]
            [kimun.datalevin.interface :as datalevin]
            [kimun.http.core :as h]
            [kimun.mcp.command :as cmd-mcp]
            [kimun.mcp.mcp :as mcp]
            [kimun.session-command.interface :as plugin]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.test-util.interface :as ktu]
            [kimun.tree-sitter.interface :as ts]))

(def env {"USER" "tester"})

(defn- run [cwd & argv]
  (:envelope (main/run (vec argv) env (str cwd))))

(defn- setup-governed-project!
  []
  (let [dir (ktu/temp-dir "kimun-plugins-cli-")]
    (fs/create-dirs (fs/path dir "kimun" "plugins"))
    (fs/create-dirs (fs/path dir "docs"))
    (fs/create-dirs (fs/path dir "src"))
    (spit (str (fs/path dir "docs" "spec.md"))
          "---\nid: spec-1\nstatus: draft\n---\n\n# Overview\n\nInitial overview paragraph.\n\n## Details\n\nPara 1.\n\nPara 2.\n\nPara 3.\n")
    (spit (str (fs/path dir "src" "sample.clj"))
          "(ns sample.core)\n\n(defn greet\n  \"Validates and greets a named user cleanly.\"\n  [user]\n  (str \"hello \" user))\n")
    (spit (str (fs/path dir "kimun" "model.clj"))
          (str "(ns project.model)\n"
               "(relation depends-on \"A depends on B\")\n"
               "(depends-on web api)\n"
               "(depends-on api db)\n"
               "(def-type SpecDoc {:kind :markdown :required-keys [\"id\" \"status\"] :sections [\"Overview\" \"Details\"]})\n"
               "(def-type PublicDocstring {:kind :docstring :non-blank? true :min-length 10})\n"
               "(type-of (at \"docs/spec.md\") SpecDoc)\n"
               "(type-of (at \"src/sample.clj\" {:docstring \"greet\"}) PublicDocstring)\n"))
    (spit (str (fs/path dir "kimun" "plugins" "audit.clj"))
          (str "(ns project.plugins.audit (:require [project.model]))\n"
               "(def-plugin audit {:doc \"Governed audit plugin\"})\n"
               "(def-command audit stats\n"
               "  {:doc \"Return proposition count and optional label\"\n"
               "   :read-only true\n"
               "   :mcp {:arg \"label\"}}\n"
               "  (fn [args _opts _ctx]\n"
               "    {:plugin \"audit\" :label (first args) :props (count (q)) :summary (summary)}))\n"))
    dir))

(deftest direct-sexpr-eval-datalog-and-stateful-repl
  (let [dir (setup-governed-project!)]
    (testing "direct '(...)' evaluates summary and Datomic Datalog queries"
      (let [r1 (run dir "(summary)")
            r2 (run dir "(q [:find ?b :where [?p :prop/r \"project.model/depends-on\"] [?p :prop/a ?a] [?a :term/name \"web\"] [?p :prop/b ?be] [?be :term/name ?b]])")]
        (is (true? (:ok r1)) (pr-str r1))
        (is (= (if (datalevin/available?) :datalevin :memory) (get-in r1 [:data :backend])))
        (is (= 4 (get-in r1 [:data :value :propositions])))
        (is (true? (:ok r2)) (pr-str r2))
        (is (= #{["api"]} (set (get-in r2 [:data :value]))))))
    (testing "read-only mode rejects mutating S-expressions"
      (let [bad (run dir "eval" "--read-only" "--" "(assert-prop project.model/depends-on web hacker)")]
        (is (false? (:ok bad)))
        (is (= 3 (:exit bad)))
        (is (= "eval/read-only" (get-in bad [:error :type])))))
    (testing "stateful kimun repl keeps state across S-expressions on stdin"
      (let [out (with-out-str
                  (binding [*in* (java.io.StringReader.
                                  "(def-relation custom-rel \"rel doc\")\n(defn mk [x] (symbol (str \"k.\" x)))\n(custom-rel (mk \"a\") target)\n(q {:r \"custom-rel\"})\n:quit\n")]
                    (let [e (run dir "repl" "--memory")]
                      (is (true? (:ok e)))
                      (is (= 4 (get-in e [:data :evaluated]))))))
            lines (mapv #(json/parse-string % true) (remove str/blank? (str/split-lines out)))]
        (is (= 4 (count lines)))
        (is (every? :ok lines))
        (is (= 1 (count (get-in (last lines) [:data :value]))))))))

(deftest plugins-cli-governed-command-and-dynamic-mcp
  (let [dir (setup-governed-project!)]
    (testing "plugins list shows both :base and :governed plugins"
      (let [lst (run dir "plugins" "list")
            shw (run dir "plugins" "show" "audit")
            by-name (into {} (map (juxt :name identity)) (get-in lst [:data :plugins]))]
        (is (true? (:ok lst)) (pr-str lst))
        (is (= :base (get-in by-name ["eval" :origin])))
        (is (= :governed (get-in by-name ["audit" :origin])))
        (is (= ["stats"] (mapv :name (get-in shw [:data :commands]))))))
    (testing "governed plugin registers a working CLI subcommand"
      (let [r (run dir "audit" "stats" "nightly")]
        (is (true? (:ok r)) (pr-str r))
        (is (= "audit" (get-in r [:data :plugin])))
        (is (= "nightly" (get-in r [:data :label])))
        (is (= 4 (get-in r [:data :props])))))
    (testing "governed plugin marked :mcp exposes dynamic MCP tool and executes via main/run"
      (let [ctx {:env env
                 :sdk 'kimun.service.sdk/fns
                 :cwd (str dir)
                 :version "2.0"
                 :extra-tools (plugin/governed-mcp-tools (str dir) service-sdk/fns)}
            listed (json/parse-string (mcp/handle-line "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}" ctx))
            tool-names (mapv #(get % "name") (get-in listed ["result" "tools"]))
            called (json/parse-string (mcp/handle-line "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"kimun_audit_stats\",\"arguments\":{\"label\":\"mcp-run\"}}}" ctx))
            inner (json/parse-string (get-in called ["result" "content" 0 "text"]) true)]
        (is (some #{"kimun_audit_stats"} tool-names))
        (is (false? (get-in called ["result" "isError"])))
        (is (true? (:ok inner)))
        (is (= "mcp-run" (get-in inner [:data :label])))))))

(deftest types-check-compact-and-http-routes
  (let [dir (setup-governed-project!)]
    (testing "types list, types check (pass + failure), and types compact --cluster"
      (let [lst (run dir "types" "list")
            chk (run dir "types" "check")
            cmp (run dir "types" "compact" "docs/spec.md" "--cluster")]
        (is (true? (:ok lst)))
        (is (= 2 (get-in lst [:data :summary :types])))
        (when (ts/available?)
          (is (true? (:ok chk)) (pr-str chk))
          (is (= 2 (get-in chk [:data :valid]))))
        (is (true? (:ok cmp)))
        (is (< (get-in cmp [:data :summary :compacted-nodes])
               (get-in cmp [:data :summary :original-blocks]))
            "3 adjacent paragraphs compact into 1 compacted-run")
        (is (= 1 (count (get-in cmp [:data :clusters])))))
      ;; Break spec.md required key -> types check exits 3
      (spit (str (fs/path dir "docs" "spec.md")) "# Only Heading\n")
      (let [fail-chk (run dir "types" "check")]
        (is (false? (:ok fail-chk)))
        (is (= 3 (:exit fail-chk)))
        (is (= "types/invalid" (get-in fail-chk [:error :type])))))
    (testing "HTTP routes /plugins, /db/summary, /db/query, /types/check"
      (let [server (h/start! {:store (str dir "/.kimun") :cwd (str dir) :env env :sdk 'kimun.service.sdk/fns})
            base (str "http://127.0.0.1:" (:port server))]
        (try
          (let [r-pl (http/get (str base "/plugins") {:throw false})
                r-sum (http/get (str base "/db/summary") {:throw false})
                r-q (http/post (str base "/db/query")
                               {:headers {"Content-Type" "application/json"}
                                :body (json/generate-string {:query "(count (q {:r \"project.model/depends-on\"}))"})
                                :throw false})
                j-pl (json/parse-string (:body r-pl) true)
                j-sum (json/parse-string (:body r-sum) true)
                j-q (json/parse-string (:body r-q) true)]
            (is (= 200 (:status r-pl)))
            (is (some #(= "audit" (:name %)) (get-in j-pl [:data :plugins])))
            (is (= 200 (:status r-sum)))
            (is (= 4 (get-in j-sum [:data :value :propositions])))
            (is (= 200 (:status r-q)))
            (is (= 2 (get-in j-q [:data :value]))))
          (finally
            (h/stop! server)))))))

(deftest governed-command-sees-reading-propositions
  (let [dir2 (setup-governed-project!)]
    (testing "governed plugin command sees propositions emitted by (reading ...)"
      (spit (str (fs/path dir2 "kimun" "obs.clj"))
            (str "(ns project.obs (:require [project.model]))\n"
                 "(relation flagged \"Doc A has flag B.\")\n"
                 "(reading (files \"docs/*.md\")\n"
                 "  (fn [doc] (when-let [id (get (:front doc) \"id\")] (flagged (symbol id) \"yes\"))))\n"
                 "(def-plugin reader-audit {:doc \"Reader audit\"})\n"
                 "(def-command reader-audit count-flagged {:doc \"Count observed flagged docs\" :read-only true}\n"
                 "  (fn [_args _opts _ctx] {:flagged (count (q {:r \"project.obs/flagged\"}))}))\n"))
      (let [res (run dir2 "reader-audit" "count-flagged")]
        (is (true? (:ok res)) (pr-str res))
        (is (= {:flagged 1} (:data res)))))))

(deftest governed-command-can-write-files-via-sdk
  (let [dir (setup-governed-project!)]
    (testing "governed plugin command can read/write project files and respects --read-only"
      (spit (str (fs/path dir "kimun" "writer.clj"))
            (str "(ns project.writer (:require [project.model]))\n"
                 "(def-plugin writer {:doc \"File writer plugin\"})\n"
                 "(def-command writer add-note {:doc \"Create note markdown file\"}\n"
                 "  (fn [args _opts _ctx]\n"
                 "    (let [slug (or (first args) \"demo\")\n"
                 "          path (str \"docs/\" slug \".md\")\n"
                 "          res (write-file! path (str \"---\\nid: \" slug \"\\n---\\n# \" slug \"\\n\"))]\n"
                 "      {:written (:written res) :path path :exists (some? (:content (read-file path)))})))\n"))
      (let [dr (run dir "declare" "read" "--format" "json")
            ro (run dir "writer" "add-note" "blocked-note" "--read-only" "--memory")
            wr (run dir "writer" "add-note" "live-note" "--memory")]
        (is (true? (:ok dr)) (pr-str dr))
        (is (false? (:ok ro)) (pr-str ro))
        (is (= "eval/read-only" (get-in ro [:error :type])))
        (is (not (fs/exists? (fs/path dir "docs" "blocked-note.md"))))
        (is (true? (:ok wr)) (pr-str wr))
        (is (= {:written true :path "docs/live-note.md" :exists true} (:data wr)))
        (is (fs/exists? (fs/path dir "docs" "live-note.md")))))))

(deftest a-plugin-command-asks-for-the-shacl-verdict
  (if-not (fs/exists? (semantic/python-path))
    (is true "semantic adapter not installed here; pySHACL path skipped")
    (let [dir (ktu/temp-dir "kimun-plugin-shacl-")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "people.clj"))
            (str "(ns people (:require [vocab.sh :as sh] [vocab.rdf :as rdf]))\n"
                 "(relation age \"A has age B.\" {:kind :datatype})\n"
                 "(sh/NodeShape PersonShape {sh/targetClass Person sh/property [{sh/path age sh/minInclusive 0}]})\n"
                 "(rdf/type bob Person)\n(age bob -3)\n"
                 "(def-plugin judge {:doc \"Judges the data\"})\n"
                 "(def-command judge report {:doc \"SHACL report\" :read-only true}\n"
                 "  (fn [_args _opts _ctx] (validate-shapes)))\n"
                 "(def-command judge fact {:doc \"Operational value of the ages\" :read-only true}\n"
                 "  (fn [_args _opts _ctx]\n"
                 "    {:values (mapv (fn [p] (:value (operational-value (:id p)))) (q {:r \"people/age\"}))}))\n"))
      (let [e (run dir "judge" "report")]
        (is (true? (:ok e)) (pr-str e))
        (is (false? (get-in e [:data :conforms])))
        (is (= ["bob"] (mapv :focus (get-in e [:data :results])))))
      (let [e (run dir "judge" "fact")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["false"] (mapv name (get-in e [:data :values]))))))))
