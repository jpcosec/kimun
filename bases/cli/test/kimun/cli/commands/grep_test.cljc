(ns kimun.cli.commands.grep-test
  "The `kimun grep` surfaces over one temp git project: CLI, SDK `(grep …)`,
   `GET /api/grep`, MCP `kimun_grep` and Code Mode `sdk/grep` all answer the
   same content search (git-ignored and binary files out), read-only."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.http.core :as http]
            [kimun.http.routes :as routes]
            [kimun.mcp.mcp :as mcp]))

(defn- git! [dir & args]
  (let [r (apply process/process {:dir (str dir) :out :string :err :string} "git" args)
        {:keys [exit err]} @r]
    (is (zero? exit) (str "git " (str/join " " args) ": " err))))

(defn- project []
  (let [dir (fs/create-temp-dir {:prefix "kimun-grep-cli-"})]
    (git! dir "init" "-q")
    (spit (str (fs/path dir ".gitignore")) "ignored.txt\n")
    (fs/create-dirs (fs/path dir "src"))
    (spit (str (fs/path dir "src" "a.clj")) "(ns a)\n;; the Needle here\nplain\n")
    (spit (str (fs/path dir "ignored.txt")) "needle ignored\n")
    (fs/write-bytes (fs/path dir "blob.bin") (.getBytes "needle\u0000 binary" "UTF-8"))
    dir))

(defn- run [dir & argv]
  (:envelope (main/run (vec argv) {} (str dir))))

(deftest cli-grep-searches-the-project-and-nothing-else
  (let [dir (project)]
    (try
      (let [e (run dir "grep" "needle" "--ignore-case" "--glob" "src/**" "--context" "1")]
        (is (true? (:ok e)) (pr-str e))
        (is (= "grep" (:command e)))
        (let [m (first (get-in e [:data :matches]))]
          (is (= {:path "src/a.clj" :line 2 :column 8 :text ";; the Needle here"
                  :before ["(ns a)"] :after ["plain"]}
                 m))
          (is (= 1 (:files-searched (:data e))))
          (is (false? (:truncated (:data e))))))
      (let [e (run dir "grep" "needle")]
        (is (= [] (get-in e [:data :matches])) "case-sensitive: only the ignored/binary files hold it")
        (is (= 2 (:files-searched (:data e))) ".gitignore and src/a.clj are searched; the binary is not"))
      (testing "unreadable option values are usage errors, on the CLI too"
        (is (= :cli/usage (keyword (get-in (run dir "grep" "(") [:error :type]))))
        (is (= 6 (:exit (run dir "grep" "("))))
        (is (= 6 (:exit (run dir "grep" "x" "--limit" "0"))))
        (is (= 6 (:exit (run dir "grep")))))
      (finally (fs/delete-tree dir)))))

(deftest sdk-grep-is-the-same-answer
  (let [dir (project)]
    (try
      (let [e (run dir "eval" "--read-only" "--" "(grep \"needle\" {:ignore-case true :glob \"src/**\"})")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["src/a.clj"] (mapv :path (get-in e [:data :value :matches]))))
        (is (= 2 (get-in e [:data :value :matches 0 :line]))))
      (finally (fs/delete-tree dir)))))

(deftest http-and-mcp-grep-are-the-same-answer
  (let [dir (project)]
    (try
      (let [h (http/handler routes/routes {:cwd (str dir) :env {} :sdk 'kimun.service.sdk/fns})
            r (h {:request-method :get :uri "/api/grep"
                  :headers {"host" "127.0.0.1"}
                  :query-string "pattern=needle&ignore-case=1&glob=src/**&glob=*.md&context=1"})
            body (json/parse-string (:body r) true)
            mcp-res (json/parse-string
                     (mcp/handle-line
                      (json/generate-string
                       {"jsonrpc" "2.0" "id" 1 "method" "tools/call"
                        "params" {"name" "kimun_grep"
                                  "arguments" {"pattern" "needle" "ignore_case" true
                                               "glob" ["src/**"] "context" 1}}})
                      {:env {} :cwd (str dir) :version "test" :sdk 'kimun.service.sdk/fns}))]
        (is (= 200 (:status r)) (str (:body r)))
        (is (= ["src/a.clj"] (mapv :path (get-in body [:data :matches]))))
        (is (= ["(ns a)"] (get-in body [:data :matches 0 :before]))
            "both globs reached the CLI (src/** matched; *.md searched nothing here)")
        (is (false? (get-in mcp-res ["result" "isError"])) (pr-str mcp-res))
        (let [env (json/parse-string (get-in mcp-res ["result" "content" 0 "text"]) true)]
          (is (= ["src/a.clj"] (mapv :path (get-in env [:data :matches]))))))
      (let [h (http/handler routes/routes {:cwd (str dir) :env {} :sdk 'kimun.service.sdk/fns})
            r (h {:request-method :get :uri "/api/grep" :headers {"host" "127.0.0.1"}})]
        (is (not= 200 (:status r)) "no pattern is a missing-parameter failure"))
      (finally (fs/delete-tree dir)))))

(deftest code-mode-sdk-grep-is-read-only-there-too
  (let [dir (project)]
    (try
      (let [e (run dir "code" "eval" "--"
                   "(mapv :path (:matches (sdk/grep \"needle\" {:ignore-case true :glob \"src/**\"})))")]
        (is (true? (:ok e)) (pr-str e))
        (is (= ["src/a.clj"] (get-in e [:data :result]))))
      (finally (fs/delete-tree dir)))))
