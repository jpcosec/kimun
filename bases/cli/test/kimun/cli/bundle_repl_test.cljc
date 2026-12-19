(ns kimun.cli.bundle-repl-test
  "End-to-end integration tests verifying that the compiled standalone Babashka
   bundle (`target/kimun.jar` + `bb release --local-bb`) executes direct S-expr
   REPL, Datomic Datalog queries, stateful piped REPL, project-governed CLI
   plugins, universal typing with the bundled Tree-sitter pod, and (when locally
   present) offline `--with-datalevin` execution outside the repo."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.ports.interface.datalevin :as datalevin]
            [kimun.ports.interface.treesitter :as ts]))

(def ^:private root (str (fs/absolutize ".")))
(def ^:private clean-env {"PATH" "/usr/bin:/bin"})

(defn- run-bin
  "Executes extracted standalone `launcher` in `dir` under `env` and optional `stdin`."
  ([launcher dir env args] (run-bin launcher dir env args nil))
  ([launcher dir env args stdin]
   (let [opts (cond-> {:dir (str dir) :env env :out :string :err :string :continue true}
                stdin (assoc :in stdin))
         r (apply p/shell opts launcher args)]
     {:exit (:exit r) :out (:out r) :err (:err r)})))

(deftest compiled-babashka-bundle-runs-repl-plugins-typing-and-datalevin
  (fs/with-temp-dir [tmp {:prefix "kimun-bundle-repl-"}]
    (let [tmp-jar (str (fs/path tmp "kimun.jar"))
          out-dir (str (fs/path tmp "dist"))
          ext-dir (str (fs/path tmp "ext"))
          proj (fs/path tmp "proj")
          empty-home (str (fs/path tmp "empty-home"))
          pod-flag (when-not (ts/available?) ["--without-pod"])
          jar-res (p/shell {:dir root :out :string :err :string :continue true}
                           "bb" "--classpath" "resources:bases/cli/src:bases/http/src:bases/mcp/src:components/action/src:components/analysis/src:components/anchoring/src:components/base/src:components/capabilities/src:components/clojure/src:components/code-mode/src:components/code/src:components/declare/src:components/detector/src:components/doctor/src:components/errors/src:components/graph/src:components/languages/src:components/links/src:components/markdown/src:components/models/src:components/notation/src:components/ops/src:components/out/src:components/pdf/src:components/pkg/src:components/ports/src:components/projection/src:components/query/src:components/rdf/src:components/runtime/src:components/scxml/src:components/session/src:components/specir-core/src:components/support/src:components/trees/src:components/typing/src:components/views/src:components/workspace-io/src:components/yaml/src" "uberjar" tmp-jar "-m" "kimun.cli.main")
          _ (is (zero? (:exit jar-res)) (:err jar-res))
          rel-args (into ["bb" "scripts/release.clj" "--local-bb" "--platforms" "linux-amd64"
                          "--out" out-dir "--jar" tmp-jar]
                         pod-flag)
          rel-res (apply p/shell {:dir root :out :string :err :string :continue true} rel-args)
          _ (is (zero? (:exit rel-res)) (:err rel-res))
          summary (edn/read-string (:out rel-res))
          [bundle] (:bundles summary)
          launcher (str (fs/path ext-dir (fs/file-name (:dir bundle)) "bin" "kimun"))]
      (fs/create-dirs ext-dir)
      (fs/create-dirs empty-home)
      (p/shell {:out :string} "tar" "-xzf" (:archive bundle) "-C" ext-dir)
      (fs/create-dirs (fs/path proj "kimun" "plugins"))
      (fs/create-dirs (fs/path proj "docs"))
      (fs/create-dirs (fs/path proj "src"))
      (spit (str (fs/path proj "docs" "guide.md"))
            "---\nid: g1\n---\n\n# Guide\n\nConcise user documentation.\n")
      (spit (str (fs/path proj "src" "app.clj"))
            "(ns demo.app)\n(defn run-app\n  \"Starts the bundled demo service cleanly.\"\n  [] :started)\n")
      (spit (str (fs/path proj "kimun" "model.clj"))
            (str "(ns app.core)\n"
                 "(relation depends-on \"A depends on B\")\n"
                 "(depends-on gateway auth)\n"
                 "(depends-on auth cache)\n"
                 "(def-type GuideDoc {:kind :markdown :required-keys [\"id\"] :sections [\"Guide\"]})\n"
                 "(def-type AppDocstring {:kind :docstring :non-blank? true :min-length 10})\n"
                 "(type-of (at \"docs/guide.md\") GuideDoc)\n"
                 "(type-of (at \"src/app.clj\" {:docstring \"run-app\"}) AppDocstring)\n"))
      (spit (str (fs/path proj "kimun" "plugins" "hello.clj"))
            (str "(ns app.plugins.hello (:require [app.core]))\n"
                 "(def-plugin hello {:doc \"Bundled test plugin\"})\n"
                 "(def-command hello ping {:doc \"Echo count\" :read-only true}\n"
                 "  (fn [args _ _] {:pong true :who (first args) :total (count (q))}))\n"))
      (testing "standalone bundle executes direct S-expr and Datomic Datalog queries"
        (let [r1 (run-bin launcher proj (assoc clean-env "HOME" empty-home) ["--memory" "(summary)"])
              j1 (json/parse-string (:out r1) true)
              r2 (run-bin launcher proj (assoc clean-env "HOME" empty-home)
                          ["--memory" "(q [:find ?a ?b :where [?p :prop/r \"app.core/depends-on\"] [?p :prop/a ?ae] [?ae :term/name ?a] [?p :prop/b ?be] [?be :term/name ?b]])"])
              j2 (json/parse-string (:out r2) true)]
          (is (zero? (:exit r1)) (:err r1))
          (is (true? (:ok j1)))
          (is (= 4 (get-in j1 [:data :value :propositions])))
          (is (zero? (:exit r2)) (:err r2))
          (is (= #{["gateway" "auth"] ["auth" "cache"]}
                 (set (get-in j2 [:data :value]))))))
      (testing "standalone bundle executes stateful piped REPL"
        (let [r (run-bin launcher proj (assoc clean-env "HOME" empty-home)
                         ["repl" "--memory"]
                         "(def-relation owns \"Owns\")\n(owns team gateway)\n(q {:r \"owns\"})\n:quit\n")
              lines (mapv #(json/parse-string % true) (remove str/blank? (str/split-lines (:out r))))]
          (is (zero? (:exit r)) (:err r))
          (is (= 3 (count lines)))
          (is (every? :ok lines))
          (is (= 1 (count (get-in (last lines) [:data :value]))))))
      (testing "standalone bundle lists and runs governed CLI plugins"
        (let [lst (run-bin launcher proj (assoc clean-env "HOME" empty-home) ["plugins" "list"])
              cmd (run-bin launcher proj (assoc clean-env "HOME" empty-home) ["hello" "ping" "world" "--memory"])
              j-lst (json/parse-string (:out lst) true)
              j-cmd (json/parse-string (:out cmd) true)]
          (is (zero? (:exit lst)) (:err lst))
          (is (some #(= "hello" (:name %)) (get-in j-lst [:data :plugins])))
          (is (zero? (:exit cmd)) (:err cmd))
          (is (= {:pong true :who "world" :total 4} (:data j-cmd)))))
      (testing "standalone bundle runs universal typing check with bundled tree-sitter pod"
        (when (ts/available?)
          (let [chk (run-bin launcher proj (assoc clean-env "HOME" empty-home) ["types" "check" "--memory"])
                j-chk (json/parse-string (:out chk) true)]
            (is (zero? (:exit chk)) (str (:out chk) "\n" (:err chk)))
            (is (true? (:ok j-chk)))
            (is (= 2 (get-in j-chk [:data :valid]))))))
      (when (datalevin/available?)
        (testing "--with-datalevin bundle runs real Datalevin pod completely offline with empty HOME"
          (let [dtlv-out (str (fs/path tmp "dist-dtlv"))
                dtlv-ext (str (fs/path tmp "ext-dtlv"))
                rel2 (apply p/shell {:dir root :out :string :err :string :continue true}
                            (into ["bb" "scripts/release.clj" "--local-bb" "--platforms" "linux-amd64"
                                   "--out" dtlv-out "--jar" tmp-jar "--with-datalevin"]
                                  pod-flag))
                _ (is (zero? (:exit rel2)) (:err rel2))
                [b2] (:bundles (edn/read-string (:out rel2)))
                dtlv-dir (fs/file-name (:dir b2))
                launcher2 (str (fs/path dtlv-ext dtlv-dir "bin" "kimun"))]
            (fs/create-dirs dtlv-ext)
            (p/shell {:out :string} "tar" "-xzf" (:archive b2) "-C" dtlv-ext)
            (let [mf (edn/read-string (slurp (str (fs/path dtlv-ext dtlv-dir "MANIFEST.edn"))))
                  rb (run-bin launcher2 proj (assoc clean-env "HOME" empty-home) ["(d-backend)"])
                  jb (json/parse-string (:out rb) true)]
              (is (= "dtlv" (get-in mf [:datalevin-pod :bin])))
              (is (zero? (:exit rb)) (str (:out rb) "\n" (:err rb)))
              (is (= "datalevin" (get-in jb [:data :value]))))))))))
