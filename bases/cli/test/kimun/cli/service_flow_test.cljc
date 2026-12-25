(ns kimun.cli.service-flow-test
  "What goes through the socket of the service beyond one request and its answer: `code eval`
   whose worker asks the service back, two requests at once, and the streams (`mcp`, `repl`,
   `eval --stdin`, `stores heartbeat`, `serve`), and what `code eval` does with the turn and
   its process when it waits or passes its time. The service started here uses a
   `KIMUN_RESIDENT_DIR` of its own and is stopped."
  (:require [babashka.fs :as fs]
            [babashka.http-client :as http]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.test-util.interface :as ktu]))

(def ^:private kimun-bin (str (fs/path (System/getProperty "user.dir") "bin" "kimun")))

(def ^:private project (atom nil))

(defn- start
  "Starts `bin/kimun argv` in the project, with `opts` for `babashka.process`."
  [opts argv]
  (let [{:keys [root rdir]} @project]
    (apply process/process (merge {:dir root :err :string :extra-env {"KIMUN_RESIDENT_DIR" rdir
                                                        "XDG_CACHE_HOME" (str rdir "/cache")}}
                                  opts)
           kimun-bin argv)))

(defn- cli
  "Runs `bin/kimun argv` to its end; `:json` is its parsed stdout."
  [& argv]
  (let [res @(start {:out :string} argv)]
    (assoc res :json (try (json/parse-string (:out res) true) (catch Throwable _ nil)))))

(defn- status [] (get-in (cli "resident" "status") [:json :data]))

(use-fixtures :once
  (fn [t]
    (let [root (str (ktu/temp-dir "kimun-flow-"))]
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "p.clj")) "(ns p)\n(relation isa \"A is a B.\")\n(isa a b)\n")
      (try
        (ktu/with-service-dir
         (fn [rdir]
           (reset! project {:root root :rdir rdir})
           (cli "declare" "read")
           (t)))
        (finally (fs/delete-tree root))))))

(deftest code-eval-asks-the-service-without-blocking-it
  (let [pid (:pid (status))
        res (cli "code" "eval" "[(count (sdk/terms)) (count (:read-propositions (sdk/read)))]")]
    (is (= 0 (:exit res)) (pr-str res))
    (is (vector? (get-in res [:json :data :result])) (pr-str res))
    (is (= pid (:pid (status))) "the same service answered")))

(defn- workers
  "The live `code eval` workers among the descendants of the service `pid`."
  [pid]
  (if-let [service (.orElse (java.lang.ProcessHandle/of (long pid)) nil)]
    (->> (iterator-seq (.iterator (.descendants service)))
         (filter (fn [^java.lang.ProcessHandle h]
                   (try (str/includes? (slurp (str "/proc/" (.pid h) "/cmdline"))
                                       "kimun.command.code-mode-worker")
                        (catch java.io.IOException _ false))))
         vec)
    []))

(defn- eventually
  "True as soon as `(f)` is, false after a minute without it."
  [f]
  (let [deadline (+ (System/currentTimeMillis) 60000)]
    (loop []
      (cond
        (f) true
        (> (System/currentTimeMillis) deadline) false
        :else (do (Thread/sleep 20) (recur))))))

(def ^:private slow-extension
  "An MCP extension whose only tool creates the file `held` and takes `$1` seconds: called
   through `kimun mcp`, it keeps the turn of the service that long."
  "while IFS= read -r line; do
  id=$(printf '%s' \"$line\" | sed 's/.*\"id\":\\([0-9]*\\).*/\\1/')
  case \"$line\" in
    *'\"initialize\"'*) r='{}' ;;
    *'\"tools/list\"'*) r='{\"tools\":[{\"name\":\"slow\",\"inputSchema\":{\"type\":\"object\"}}]}' ;;
    *'\"tools/call\"'*) : > held; sleep \"$1\"; r='{\"content\":[],\"isError\":false}' ;;
    *) continue ;;
  esac
  printf '{\"jsonrpc\":\"2.0\",\"id\":%s,\"result\":%s}\\n' \"$id\" \"$r\"
done
")

(deftest the-wait-for-the-turn-is-not-evaluation-time
  (let [{:keys [root]} @project
        limit-ms 3000
        hold-s 10
        _ (spit (str (fs/path root "slow.sh")) slow-extension)
        held (fs/path root "held")
        pid (:pid (status))
        mcp (start {} ["mcp" "--extension" (str "sh slow.sh " hold-s)])
        w (io/writer (:in mcp))
        r (io/reader (:out mcp))
        send! (fn [msg] (.write w (str (json/generate-string msg) "\n")) (.flush w))]
    (try
      (send! {"jsonrpc" "2.0" "id" 1 "method" "initialize" "params" {}})
      (is (deref (future (.readLine r)) 60000 nil) "mcp is up")
      (let [ev (start {:out :string :extra-env {"KIMUN_RESIDENT_DIR" (:rdir @project)
                                                "XDG_CACHE_HOME" (str (:rdir @project) "/cache")
                                                "KIMUN_CODE_MODE_TIMEOUT_MS" (str limit-ms)}}
                      ["code" "eval" "(count (sdk/terms))"])]
        ;; the worker takes seconds to load: the turn is taken before it asks
        (is (eventually #(seq (workers pid))) "the worker started")
        (send! {"jsonrpc" "2.0" "id" 2 "method" "tools/call" "params" {"name" "slow" "arguments" {}}})
        (is (eventually #(fs/exists? held)) "the turn is taken")
        (let [t0 (System/currentTimeMillis)
              res @ev
              waited (- (System/currentTimeMillis) t0)]
          (is (= 0 (:exit res)) (pr-str res))
          (is (pos? (get-in (json/parse-string (:out res) true) [:data :result] 0)) (pr-str res))
          (is (> waited (+ limit-ms 2000)) "it waited for the turn longer than its limit")))
      (finally
        (process/destroy-tree mcp)
        (fs/delete-if-exists held)))))

(deftest an-evaluation-past-its-time-leaves-no-worker-and-the-turn-free
  (let [pid (:pid (status))
        ev (start {:out :string :extra-env {"KIMUN_RESIDENT_DIR" (:rdir @project)
                                            "XDG_CACHE_HOME" (str (:rdir @project) "/cache")
                                            "KIMUN_CODE_MODE_TIMEOUT_MS" "500"}}
                  ["code" "eval" "(while true)"])]
    (is (eventually #(seq (workers pid))) "the worker was seen running")
    (is (= "code-mode/timeout" (get-in (json/parse-string (:out @ev) true) [:error :type])))
    (is (empty? (workers pid)) "its process is dead")
    (let [res (deref (future (cli "eval" "--memory" "(+ 1 1)")) 60000 ::stuck)]
      (is (= 2 (get-in res [:json :data :value])) (pr-str res)))
    (is (= pid (:pid (status))) "the same service answered")))

(deftest two-requests-at-once-are-both-answered
  (let [runs (mapv deref [(future (cli "declare" "read"))
                          (future (cli "code" "eval" "(count (sdk/terms))"))])]
    (doseq [r runs]
      (is (= 0 (:exit r)) (pr-str r))
      (is (= "" (str/trim (str (:err r)))) "neither fell back to running locally"))))

(deftest mcp-is-relayed-and-holds-the-turn-per-message
  (let [proc (start {} ["mcp"])
        w (io/writer (:in proc))
        r (io/reader (:out proc))
        ask (fn [msg]
              (.write w (str (json/generate-string msg) "\n"))
              (.flush w)
              (json/parse-string (deref (future (.readLine r)) 60000 "{}")))]
    (try
      (is (= "kimun" (get-in (ask {"jsonrpc" "2.0" "id" 1 "method" "initialize" "params" {}})
                             ["result" "serverInfo" "name"])))
      (testing "another command runs while the stream is open"
        (is (= 0 (:exit (cli "declare" "read")))))
      (testing "a tool whose worker asks the service back"
        (let [res (ask {"jsonrpc" "2.0" "id" 2 "method" "tools/call"
                        "params" {"name" "kimun_code_eval" "arguments" {"code" "(count (sdk/terms))"}}})]
          (is (false? (get-in res ["result" "isError"])) (pr-str res))))
      (.close w)
      (is (= 0 (:exit (deref proc 30000 {:exit :timeout}))) "the end of input ends the stream")
      (finally (process/destroy-tree proc)))))

(deftest repl-and-stdin-go-through-the-socket
  (let [pid (:pid (status))
        repl @(start {:in "(+ 1 2)\n(count (q {:r \"p/isa\"}))\n" :out :string} ["repl" "--memory" "--format" "text"])
        ev @(start {:in "(* 6 7)" :out :string} ["eval" "--stdin" "--memory"])]
    (is (= ["3" "1"] (take 2 (str/split-lines (:out repl)))) (pr-str repl))
    (is (= 42 (get-in (json/parse-string (:out ev) true) [:data :value])) (pr-str ev))
    (is (= pid (:pid (status))))))

(deftest heartbeat-streams-its-beats
  (let [res (cli "stores" "heartbeat" "--beats" "2" "--interval" "0.1")
        events (map #(:event (json/parse-string % true)) (str/split-lines (:out res)))]
    (is (= 0 (:exit res)) (pr-str res))
    (is (= ["started" "beat" "beat" "stopped"] events) (pr-str res))))

(deftest serve-is-turned-on-by-the-client-and-off-when-it-leaves
  (let [proc (start {} ["serve" "--port" "0"])
        r (io/reader (:out proc))]
    (try
      (let [banner (str (deref (future (.readLine r)) 60000 nil))
            url (re-find #"http://[^ ]+" banner)]
        (is url banner)
        (is (= 200 (:status (http/get (str url "/health") {:throw false}))))
        (is (= 0 (:exit (cli "declare" "read"))))
        (process/destroy-tree proc)
        (is (loop [n 0]
              (cond
                (try (http/get (str url "/health") {:throw false}) false (catch Exception _ true)) true
                (< n 100) (do (Thread/sleep 100) (recur (inc n)))
                :else false))
            "the listener is closed"))
      (finally (process/destroy-tree proc)))))
