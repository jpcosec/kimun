(ns kimun.cli.resident-test
  "End-to-end tests for the thin CLI client (`kimun.face.cli.client`) and
   per-project resident server (`kimun.cli.resident`): transparent
   forwarding, single-instance lock, external file edit invalidation, idle
   shutdown, `resident status|stop`, `KIMUN_NO_RESIDENT=1` bypass, storeless
   invariants, and non-inheritance of caller file locks."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.cli.client :as client]
            [kimun.test-util.interface :as ktu])
  (:import [java.io BufferedReader BufferedWriter]
           [java.net StandardProtocolFamily UnixDomainSocketAddress]
           [java.nio.channels Channels ServerSocketChannel]))

(def ^:private repo-root
  (System/getProperty "user.dir"))

(def ^:private kimun-bin
  (str (fs/path repo-root "bin" "kimun")))

(defn- run-cli
  "Invokes `bin/kimun` in `cwd` with `extra-env`."
  [cwd extra-env & argv]
  (let [env (merge (into {} (System/getenv)) extra-env)
        res (apply process/shell {:dir (str cwd) :extra-env env :out :string :err :string :continue true}
                   kimun-bin argv)]
    (assoc res :json (try (json/parse-string (:out res) true) (catch Throwable _ nil)))))

(defn- cli-stderr
  "The subprocess stderr without babashka's own min-version warning, which is emitted when the
  local bb is older than `bb.edn`'s `:min-bb-version` and is not kimun output."
  [res]
  (->> (str/split-lines (str (:err res)))
       (remove #(str/starts-with? % "WARNING: this project requires babashka "))
       (str/join "\n")))

(defn- setup-project!
  "Creates a minimal storeless project with one declaration and one Markdown doc."
  []
  (let [root (ktu/temp-dir "kimun-res-proj-")
        rdir (ktu/temp-dir "kr-")]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "kimun" "tasks.clj"))
          "(ns desk.tasks)\n(relation isa \"A is a B.\")\n(reading (files \"docs/*.md\")\n  (fn [doc]\n    (when-let [id (get (:front doc) \"id\")]\n      (isa (symbol id) Task))))\n")
    (spit (str (fs/path root "docs" "t1.md")) "---\nid: task-one\n---\n# One\n")
    {:root root :rdir rdir :env {"KIMUN_RESIDENT_DIR" (str rdir)}}))

(deftest transparent-resident-lifecycle-and-invalidation
  (let [{:keys [root rdir env]} (setup-project!)]
    (try
      (testing "initial resident status is not running"
        (let [st (run-cli root env "resident" "status")]
          (is (= 0 (:exit st)))
          (is (false? (get-in st [:json :data :running])))))

      (testing "declare read auto-spawns resident and does not create .kimun/"
        (let [r1 (run-cli root env "declare" "read" "--format" "json")]
          (is (= 0 (:exit r1)) (:err r1))
          (is (true? (get-in r1 [:json :ok])))
          (is (= 1 (count (get-in r1 [:json :data :read-propositions]))))
          (is (not (fs/exists? (fs/path root ".kimun"))) "storeless project stays storeless")
          (let [st (run-cli root env "resident" "status")]
            (is (true? (get-in st [:json :data :running]))))))

      (testing "second resident start fails with conflict because of single-instance lock"
        (let [dup (run-cli root env "resident" "start")]
          (is (= 4 (:exit dup)))
          (is (= "resident/already-running" (get-in dup [:json :error :type])))))

      (testing "eval forwards to resident session and reflects external disk edits"
        (let [e1 (run-cli root env "eval" "--memory" "(count (q {:r \"desk.tasks/isa\"}))")]
          (is (= 0 (:exit e1)) (:err e1))
          (is (= 1 (get-in e1 [:json :data :value]))))
        (spit (str (fs/path root "docs" "t2.md")) "---\nid: task-two\n---\n# Two\n")
        (let [r2 (run-cli root env "declare" "read" "--format" "json")
              e2 (run-cli root env "eval" "--memory" "(count (q {:r \"desk.tasks/isa\"}))")]
          (is (= 2 (count (get-in r2 [:json :data :read-propositions]))))
          (is (= 2 (get-in e2 [:json :data :value])))))

      (testing "declare add updates disk, declare-read cache, and resident session"
        (let [a1 (run-cli root env "declare" "add" "--to" "kimun/notes.clj" "--context" "desk.notes" "(relation note \"A note.\")")
              a2 (run-cli root env "declare" "add" "--to" "kimun/notes.clj" "(note task-one \"hello\")")
              r3 (run-cli root env "declare" "read" "--format" "json")
              e3 (run-cli root env "eval" "--memory" "(count (q {:r \"desk.notes/note\"}))")]
          (is (= 0 (:exit a1)) (:err a1))
          (is (true? (get-in a1 [:json :data :added])))
          (is (= 0 (:exit a2)) (:err a2))
          (is (true? (get-in a2 [:json :data :added])))
          (is (= 1 (get-in r3 [:json :data :summary :propositions])) "declare read cache patched incrementally")
          (is (= 1 (get-in e3 [:json :data :value])))))

      (testing "mutating eval that writes kimun/*.clj invalidates declare-read cache and reloads session"
        (let [ev (run-cli root env "eval" "--memory" "(declare-add! \"kimun/notes.clj\" \"(note task-two \\\"from-eval\\\")\")")
              r4 (run-cli root env "declare" "read" "--format" "json")
              e4 (run-cli root env "eval" "--memory" "(count (q {:r \"desk.notes/note\"}))")]
          (is (= 0 (:exit ev)) (:err ev))
          (is (= 2 (get-in r4 [:json :data :summary :propositions])))
          (is (= 2 (get-in e4 [:json :data :value])))))

      (testing "declare remove updates disk, declare-read cache, and resident session"
        (let [rm (run-cli root env "declare" "remove" "--to" "kimun/notes.clj" "(note task-two \"from-eval\")")
              r5 (run-cli root env "declare" "read" "--format" "json")
              e5 (run-cli root env "eval" "--memory" "(count (q {:r \"desk.notes/note\"}))")]
          (is (= 0 (:exit rm)) (:err rm))
          (is (true? (get-in rm [:json :data :removed])))
          (is (= 1 (get-in r5 [:json :data :summary :propositions])))
          (is (= 1 (get-in e5 [:json :data :value])))))

      (testing "resident stop shuts down the daemon and removes the socket"
        (let [stop (run-cli root env "resident" "stop")
              _ (Thread/sleep 100)
              st (run-cli root env "resident" "status")]
          (is (= 0 (:exit stop)))
          (is (true? (get-in stop [:json :data :stopped])))
          (is (false? (get-in st [:json :data :running])))))

      (testing "KIMUN_NO_RESIDENT=1 bypasses resident spawning"
        (let [r (run-cli root (assoc env "KIMUN_NO_RESIDENT" "1") "declare" "read" "--format" "json")
              st (run-cli root env "resident" "status")]
          (is (= 0 (:exit r)))
          (is (false? (get-in st [:json :data :running])))))

      (finally
        (run-cli root env "resident" "stop")
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(deftest resident-idle-shutdown-and-flock-non-leakage
  (let [{:keys [root rdir env]} (setup-project!)
        idle-env (assoc env "KIMUN_RESIDENT_IDLE_MS" "400")
        lock-file (str (fs/path rdir "caller.lock"))]
    (try
      (testing "flock around bin/kimun does not deadlock consecutive calls"
        (let [c1 (process/shell {:dir (str root) :extra-env idle-env :out :string :err :string :continue true}
                                "flock" "-w" "2" lock-file kimun-bin "declare" "read" "--format" "json")
              c2 (process/shell {:dir (str root) :extra-env idle-env :out :string :err :string :continue true}
                                "flock" "-w" "2" lock-file kimun-bin "eval" "--memory" "(summary)")]
          (is (= 0 (:exit c1)) (:err c1))
          (is (= 0 (:exit c2)) (:err c2))))

      (testing "resident exits automatically after idle timeout"
        (Thread/sleep 700)
        (let [st (run-cli root env "resident" "status")]
          (is (false? (get-in st [:json :data :running])))))

      (finally
        (run-cli root env "resident" "stop")
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(deftest resident-reuses-warm-session-for-governed-plugins
  (let [{:keys [root rdir env]} (setup-project!)]
    (try
      (spit (str (fs/path root "kimun" "plug.clj"))
            (str "(ns desk.plug (:require [desk.tasks]))\n"
                 "(def-plugin board {:doc \"Demo board plugin\"})\n"
                 "(def-command board count-tasks {:doc \"Count tasks\" :read-only true}\n"
                 "  (fn [_args _opts _ctx] {:tasks (count (q {:r \"desk.tasks/isa\"}))}))\n"))
      (testing "consecutive governed plugin calls hit resident warm session and track doc updates"
        (let [c1 (run-cli root env "board" "count-tasks" "--memory")
              _ (spit (str (fs/path root "docs" "t2.md")) "---\nid: task-two\n---\n# Two\n")
              c2 (run-cli root env "board" "count-tasks" "--memory")
              unk (run-cli root env "nonexistent-group" "sub" "--memory")
              st (run-cli root env "resident" "status")]
          (is (= 0 (:exit c1)) (:err c1))
          (is (= 1 (get-in c1 [:json :data :tasks])) (pr-str c1))
          (is (= 0 (:exit c2)) (:err c2))
          (is (= 2 (get-in c2 [:json :data :tasks])) (pr-str c2))
          (is (false? (get-in unk [:json :ok])))
          (is (true? (get-in st [:json :data :running])))
          (is (= 1 (get-in st [:json :data :sessions])))))

      (finally
        (run-cli root env "resident" "stop")
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(defn- serve-fake
  "Serves `answer-fn` on `srv` for `:run` ops and `ping` for `:ping`, until `srv` closes."
  [srv answer-fn ping]
  (let [server (Thread.
                ^Runnable
                (fn []
                  (loop []
                    (when-let [conn (try (.accept srv) (catch Throwable _ nil))]
                      (with-open [c conn]
                        (let [r (BufferedReader. (Channels/newReader c "UTF-8"))
                              w (BufferedWriter. (Channels/newWriter c "UTF-8"))]
                          (when-let [line (.readLine r)]
                            (let [req (json/parse-string line true)
                                  resp (if (= "ping" (:op req))
                                         ping
                                         (answer-fn req))]
                              (.write w (str (json/generate-string resp) "\n"))
                              (.flush w)))))
                      (recur)))))]
    (.setDaemon server true)
    (.start server)))

(defn- with-fake-resident
  "Binds a fake resident at `root`'s socket that answers `{:op :ping}` with `ping` (default: a
   resident that lists no `:groups`, as an older one does) and every `:run` with
   `(answer-fn req)`, calls `f` with `{:root :env}` and tears it down."
  ([answer-fn f] (with-fake-resident answer-fn f {:ok true :pid 424242}))
  ([answer-fn f ping]
  (let [root (ktu/temp-dir "kimun-fake-proj-")
        rdir (ktu/temp-dir "kr-")
        env {"KIMUN_RESIDENT_DIR" (str rdir)}
        sock (fs/path (:socket (client/runtime-paths (merge (into {} (System/getenv)) env) (str root))))
        srv (ServerSocketChannel/open StandardProtocolFamily/UNIX)]
    (fs/create-dirs (fs/path root "kimun"))
    (spit (str (fs/path root "kimun" "p.clj"))
          "(ns p)\n(relation isa \"A is a B.\")\n(isa a b)\n(isa b a)\n")
    (fs/create-dirs (fs/parent sock))
    (.bind srv (UnixDomainSocketAddress/of (str sock)))
    (serve-fake srv answer-fn ping)
    (try
      (f {:root root :env env})
      (finally
        (.close srv)
        (fs/delete-tree root)
        (fs/delete-tree rdir))))))

(deftest a-resident-running-older-code-does-not-answer-for-the-cli
  ;; The resident serves the code it loaded at start. After `kimun graph` was added, a live
  ;; resident answered `unknown subcommand` and the CLI reported that answer (2026-12-13): the
  ;; CLI now runs such a command locally instead, which is where the answer is right.
  (with-fake-resident
    (fn [_]
      {:exit 6 :err "" :streamed false
       :output (str (json/generate-string
                     {:ok false
                      :error {:type "cli/usage"
                              :message "unknown subcommand `graph cycles`; known: "}})
                    "\n")})
    (fn [{:keys [root env]}]
      (let [res (run-cli root env "graph" "cycles")]
        (is (= 0 (:exit res)) (pr-str res))
        (is (str/includes? (str (:err res)) "older code") (pr-str (:err res)))
        (is (true? (get-in res [:json :ok])) (pr-str res))
        (is (= [["a" "b"]] (get-in res [:json :data])) (pr-str res))))))

(deftest a-residents-own-project-load-does-not-answer-for-the-cli
  ;; 2026-12-14: a live resident with stale session state answered `models check`, `find x` and
  ;; `graph export` with exit 3 `graph/bad-object-kind`, while the same argv was right locally.
  ;; That error is the resident's own project load, so the CLI runs the command locally.
  (with-fake-resident
    (fn [_]
      {:exit 3 :err "" :streamed false
       :output (str (json/generate-string
                     {:ok false :exit 3
                      :error {:type "graph/bad-object-kind"
                              :message "relation `p/isa` is :object and requires a non-literal object"}})
                    "\n")})
    (fn [{:keys [root env]}]
      (let [res (run-cli root env "graph" "cycles")]
        (is (= 0 (:exit res)) (pr-str res))
        (is (str/includes? (str (:err res)) "could not answer") (pr-str (:err res)))
        (is (true? (get-in res [:json :ok])) (pr-str res))
        (is (= [["a" "b"]] (get-in res [:json :data])) (pr-str res))))))

(deftest a-resident-that-does-not-list-the-group-is-skipped-without-noise
  ;; A resident freezes `groups` at start, so a group added later is not in its ping `:groups`.
  ;; The client now skips forwarding for it silently: the local run answers and nothing is said
  ;; on stderr, instead of a round trip that can only produce a stale `unknown subcommand`.
  (with-fake-resident
    (fn [_]
      {:exit 6 :err "" :streamed false
       :output (str (json/generate-string
                     {:ok false
                      :error {:type "cli/usage" :message "unknown subcommand `graph cycles`"}})
                    "\n")})
    (fn [{:keys [root env]}]
      (let [res (run-cli root env "graph" "cycles")]
        (is (= 0 (:exit res)) (pr-str res))
        (is (= "" (cli-stderr res)) (pr-str (:err res)))
        (is (= [["a" "b"]] (get-in res [:json :data])) (pr-str res))))
    {:ok true :pid 424242 :groups ["declare" "eval"]}))

(deftest a-resident-recovers-after-the-project-declarations-are-fixed
  ;; 2026-12-14: a resident whose project load fails (`graph/bad-object-kind`) answered unrelated
  ;; commands with that failure. The CLI now runs those locally, and the resident itself is not
  ;; poisoned: once the declarations are fixed the next command reloads and answers.
  (let [root (ktu/temp-dir "kimun-baddecl-proj-")
        rdir (ktu/temp-dir "kr-")
        env {"KIMUN_RESIDENT_DIR" (str rdir)}
        decl (fs/path root "kimun" "p.clj")]
    (fs/create-dirs (fs/path root "kimun"))
    (spit (str decl) "(ns p)\n(relation isa \"object-only\" {:kind :object})\n(isa (at \"kimun/p.clj\") \"a-literal-object\")\n")
    (try
      (let [bad (run-cli root env "declare" "read")]
        (is (= 3 (:exit bad)) (pr-str bad))
        (is (str/includes? (str (:err bad)) "could not answer") (pr-str (:err bad)))
        (is (= "graph/bad-object-kind" (get-in bad [:json :error :type])) (pr-str bad)))
      (spit (str decl) "(ns p)\n(relation isa \"A is a B.\")\n(isa a b)\n(isa b a)\n")
      (let [ok (run-cli root env "declare" "read")]
        (is (= 0 (:exit ok)) (pr-str ok))
        (is (= "" (cli-stderr ok)) (pr-str (:err ok)))
        (is (true? (get-in ok [:json :ok])) (pr-str ok)))
      (finally
        (run-cli root env "resident" "stop")
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(deftest resident-status-names-the-groups-the-resident-does-not-know
  ;; `resident status` now says which local groups the resident's frozen map lacks, so a stale
  ;; resident (06 §resident) is visible without guessing why a group is answered locally.
  (with-fake-resident
    (fn [_]
      {:ok true :pid 424242 :root "/tmp/x" :groups ["declare" "eval"] :sessions 0})
    (fn [{:keys [root env]}]
      (let [st (run-cli root env "resident" "status")
            data (get-in st [:json :data])]
        (is (= 0 (:exit st)) (pr-str st))
        (is (true? (:stale? data)) (pr-str data))
        (is (some #{"graph"} (:missing-groups data)) (pr-str data))
        (is (not (some #{"declare"} (:missing-groups data))) (pr-str data))))
    {:ok true :pid 424242 :groups ["declare" "eval"]}))
