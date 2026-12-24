(ns kimun.cli.code-mode-mcp-test
  "End-to-end tests for `kimun code catalog|eval` and MCP tools `kimun_code_catalog`
   and `kimun_code_eval`: grouping `:mutated` anchors by `:path`, leading-dash
   expressions via `--`, 64 KiB output cap, sandbox rejection, and hard timeout
   process cleanup with immediate `kimun mcp` stdio responsiveness afterwards."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.host.interface :as hash]
            [kimun.test-util.interface :as ktu]))

(def env {"USER" "tester"})

(defn- run-in [dir & argv]
  (do
    (:envelope (main/run (vec argv) env (str dir)))))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- tree-digest [dir]
  (into (sorted-map)
        (for [f (fs/glob dir "**" {:hidden true})
              :when (and (fs/regular-file? f)
                         (not (re-find #"(^|/)\.git(/|$)" (str (fs/relativize dir f)))))]
          [(str (fs/relativize dir f)) (hash/sha256-hex (fs/read-all-bytes (str f)))])))

(defn- setup-anchored-project!
  "Creates a temp git repo with store, pointer, declaration anchors, and mutated docs."
  []
  (let [dir (ktu/temp-dir "kimun-code-mcp-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (git! dir "init" "-q")
    (git! dir "config" "user.email" "t@e")
    (git! dir "config" "user.name" "t")
    (spit (str (fs/path dir "docs" "spec.md")) "# Spec\n\nOne.\n\nTwo.\n")
    (spit (str (fs/path dir "docs" "notes.md")) "# Notes\n\nAlpha.\n")
    (spit (str (fs/path dir "kimun" "a.clj"))
          (str "(ns p.a)\n"
               "(relation anchors \"X anchors Y.\")\n"
               "(anchors p1 (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1}))\n"
               "(anchors p2 (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 2}))\n"
               "(anchors n1 (at \"docs/notes.md\" [\"Notes\"] {:type :paragraph :n 1}))\n"))
    (git! dir "add" "docs" "kimun")
    (git! dir "commit" "-qm" "base")
    (is (true? (:ok (run-in dir "stores" "seen" "--set" "HEAD"))))
    ;; Mutate paragraph 2 in docs/spec.md and paragraph 1 in docs/notes.md
    (spit (str (fs/path dir "docs" "spec.md")) "# Spec\n\nOne.\n\nTwo edited.\n")
    (spit (str (fs/path dir "docs" "notes.md")) "# Notes\n\nAlpha edited.\n")
    dir))

(defn- exchange
  "Runs `bin/kimun mcp` in `dir`, sends `lines`, closes stdin, returns parsed responses."
  [dir lines & [extra-env]]
  (ktu/with-service-dir
   (fn [rdir]
     (let [bin (str (fs/absolutize "bin/kimun"))
           p (process/process {:dir dir
                               :in (str (str/join "\n" lines) "\n")
                               :out :string
                               :err :string
                               :extra-env (merge {"USER" "tester" "KIMUN_RESIDENT_DIR" rdir} extra-env)}
                              bin "mcp")
           r @p]
       {:exit (:exit r)
        :err (:err r)
        :responses (mapv json/parse-string (remove str/blank? (str/split-lines (:out r))))}))))

(defn- call-msg [id tool-name args]
  (json/generate-string {"jsonrpc" "2.0" "id" id "method" "tools/call"
                         "params" {"name" tool-name "arguments" args}}))

(deftest cli-code-catalog-eval-and-usage-errors
  (let [dir (setup-anchored-project!)]
    (let [cat (run-in dir "code" "catalog")]
      (is (true? (:ok cat)))
      (is (= "code catalog" (:command cat)))
      (is (= 11 (count (get-in cat [:data :functions])))))
    (let [ev (run-in dir "code" "eval" "--" "(->> [1 2 3] (map inc))")]
      (is (true? (:ok ev)) (pr-str ev))
      (is (= [2 3 4] (get-in ev [:data :result])))
      (is (= "kimun.code" (get-in ev [:data :ns]))))
    (is (= 6 (:exit (run-in dir "code" "eval"))) "missing CODE is usage error")
    (is (= 6 (:exit (run-in dir "code" "unknown"))) "unknown subcommand is usage error")
    (let [bad-to (:envelope (main/run ["code" "eval" "(+ 1 2)"]
                                      {"USER" "tester" "KIMUN_CODE_MODE_TIMEOUT_MS" "abc"}
                                      (str dir)))]
      (is (= 6 (:exit bad-to)))
      (is (= "cli/usage" (get-in bad-to [:error :type]))))))

(deftest mcp-code-mode-queries-mutated-anchors-and-enforces-isolation
  (let [dir (setup-anchored-project!)
        before (tree-digest dir)
        group-expr "(->> (:anchors (sdk/anchors))
                         (filter #(= :mutated (:status %)))
                         (group-by #(get-in % [:anchor :path]))
                         (reduce-kv (fn [m k v] (assoc m k (count v))) {}))"
        resp (exchange dir
                       [(call-msg 1 "kimun_code_catalog" {})
                        (call-msg 2 "kimun_code_eval" {"code" group-expr})
                        (call-msg 3 "kimun_code_eval" {"code" "(->> [1 2 3] (map inc))"})
                        (call-msg 4 "kimun_code_eval" {"code" "(let [r (sdk/read {:declared-only true})] (get-in r [:summary :propositions]))"})
                        (call-msg 5 "kimun_code_eval" {"code" "[(:commit (sdk/seen)) (:status (sdk/health)) (count (:terms (sdk/terms))) (count (:results (sdk/about \"p1\"))) (count (:results (sdk/about-path \"docs/spec.md\"))) (count (:members (sdk/members \"docs/*.md\"))) (count (:files (sdk/changed)))]"})
                        (call-msg 6 "kimun_code_eval" {"code" "(apply str (repeat 70000 \"a\"))"})
                        (call-msg 7 "kimun_code_eval" {"code" "(spit \"/tmp/kimun-mcp-forbidden.txt\" \"x\")"})
                        (call-msg 8 "kimun_code_eval" {"code" "(sdk/add {:to \"kimun/a.clj\" :form \"(anchors z (at \\\"docs/spec.md\\\"))\"})"})
                        (call-msg 9 "kimun_code_eval" {"code" "(sdk/generate)"})])
        by-id (into {} (map (juxt #(get % "id") identity)) (:responses resp))
        parse-env (fn [id]
                    (let [r (get by-id id)]
                      {:isError (get-in r ["result" "isError"])
                       :envelope (json/parse-string (get-in r ["result" "content" 0 "text"]))}))]
    (is (= 0 (:exit resp)))
    (let [{:keys [isError envelope]} (parse-env 1)]
      (is (false? isError))
      (is (= 11 (count (get-in envelope ["data" "functions"])))))
    (let [{:keys [isError envelope]} (parse-env 2)]
      (is (false? isError) (pr-str envelope))
      (is (= {"docs/spec.md" 1 "docs/notes.md" 1}
             (get-in envelope ["data" "result"]))))
    (let [{:keys [isError envelope]} (parse-env 3)]
      (is (false? isError) (pr-str envelope))
      (is (= [2 3 4] (get-in envelope ["data" "result"])))
      (is (= "kimun.code" (get-in envelope ["data" "ns"]))))
    (let [{:keys [isError envelope]} (parse-env 4)]
      (is (false? isError) (pr-str envelope))
      (is (= 3 (get-in envelope ["data" "result"]))))
    (let [{:keys [isError envelope]} (parse-env 5)]
      (is (false? isError) (pr-str envelope))
      (let [[commit status terms-cnt about-cnt about-path-cnt members-cnt changed-cnt]
            (get-in envelope ["data" "result"])]
        (is (string? commit))
        (is (= "degraded" status))
        (is (pos? terms-cnt))
        (is (= 1 about-cnt))
        (is (= 2 about-path-cnt))
        (is (= 2 members-cnt))
        (is (= 2 changed-cnt))))
    (let [{:keys [isError envelope]} (parse-env 6)]
      (is (true? isError))
      (is (= "code-mode/output-too-large" (get-in envelope ["error" "type"]))))
    (doseq [id [7 8 9]]
      (let [{:keys [isError envelope]} (parse-env id)]
        (is (true? isError))
        (is (= "code-mode/eval" (get-in envelope ["error" "type"])))))
    (is (= before (tree-digest dir)) "read-only evaluation left the project untouched")))

(defn- worker-processes
  "Live code-mode workers of the whole machine whose environment carries `marker`
   (inherited from the MCP server under test): other runs have their own."
  [marker]
  (->> (iterator-seq (.iterator (java.lang.ProcessHandle/allProcesses)))
       (filter (fn [^java.lang.ProcessHandle h]
                 (when (.isAlive h)
                   (let [cmd (.orElse (.commandLine (.info h)) "")]
                     (and (str/includes? cmd "kimun.command.code-mode-worker")
                          (str/includes? (try (slurp (str "/proc/" (.pid h) "/environ"))
                                              (catch java.io.IOException _ ""))
                                         marker))))))
       vec))

(deftest infinite-loop-times-out-kills-worker-and-mcp-stays-responsive
  (let [dir (setup-anchored-project!)
        rdir (ktu/temp-dir "kr-")
        bin (str (fs/absolutize "bin/kimun"))
        marker (str (random-uuid))
        proc (process/process {:dir dir
                               :extra-env {"USER" "tester"
                                           "KIMUN_RESIDENT_DIR" rdir
                                           "KIMUN_TEST_MARKER" marker
                                           "KIMUN_CODE_MODE_TIMEOUT_MS" "500"}}
                              bin "mcp")
        in-w (io/writer (:in proc))
        out-r (io/reader (:out proc))
        send! (fn [msg]
                (.write in-w (str (json/generate-string msg) "\n"))
                (.flush in-w)
                (json/parse-string (.readLine out-r)))]
    (try
      (let [init (send! {"jsonrpc" "2.0" "id" 1 "method" "initialize"
                         "params" {"protocolVersion" "2024-11-05"}})]
        (is (= "kimun" (get-in init ["result" "serverInfo" "name"]))))
      (let [t0 (System/currentTimeMillis)
            timeout-resp (send! {"jsonrpc" "2.0" "id" 2 "method" "tools/call"
                                 "params" {"name" "kimun_code_eval"
                                           "arguments" {"code" "(while true)"}}})
            elapsed (- (System/currentTimeMillis) t0)
            env (json/parse-string (get-in timeout-resp ["result" "content" 0 "text"]))]
        (is (true? (get-in timeout-resp ["result" "isError"])))
        (is (= "code-mode/timeout" (get-in env ["error" "type"])))
        (is (= 3 (get env "exit")))
        ;; the bound covers the start of the worker, a cold JVM, on a loaded machine
        (is (< elapsed 30000) "timeout fired without hanging")
        (Thread/sleep 50)
        (is (empty? (worker-processes marker)) "no lingering code-mode-worker process"))
      (testing "kimun mcp responds immediately to ping and another tools/call right after timeout"
        (let [t1 (System/currentTimeMillis)
              pong (send! {"jsonrpc" "2.0" "id" 3 "method" "ping"})
              ping-ms (- (System/currentTimeMillis) t1)
              cat (send! {"jsonrpc" "2.0" "id" 4 "method" "tools/call"
                          "params" {"name" "kimun_code_catalog" "arguments" {}}})
              read-r (send! {"jsonrpc" "2.0" "id" 5 "method" "tools/call"
                             "params" {"name" "kimun_declare_read" "arguments" {"declared_only" true}}})]
          (is (= {} (get pong "result")))
          (is (< ping-ms 1000))
          (is (false? (get-in cat ["result" "isError"])))
          (is (false? (get-in read-r ["result" "isError"])))))
      (finally
        (.close in-w)
        (let [done (deref proc 2000 ::still-alive)]
          (when (= done ::still-alive)
            (process/destroy-tree proc)))
        (ktu/stop-services! rdir)
        (fs/delete-tree rdir)))))
