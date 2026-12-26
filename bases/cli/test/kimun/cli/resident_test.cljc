(ns kimun.cli.resident-test
  "End-to-end tests of the CLI client (`kimun.cli.client`) and the service it launches on
   the JVM (`kimun.service.core`): forwarding, single-instance lock, external file edit
   invalidation, idle shutdown, `resident status|stop`, the failures when there is no service,
   storeless invariants, non-inheritance of caller file locks, replacement of a service of
   another build and a sent request that is not run twice. Every service started here uses
   a `KIMUN_RESIDENT_DIR` of its own and is stopped."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.cli.client :as client]
            [kimun.service-link.interface :as link]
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

(defn- tear-down!
  "Stops the service of `rdir`, checks it ended and deletes it and `root`."
  [root rdir]
  (is (ktu/stop-services! rdir) "the service was stopped")
  (fs/delete-tree root)
  (fs/delete-tree rdir))

(defn- gone?
  "True when no process of a service under `rdir` is left within ten seconds."
  [rdir]
  (let [deadline (+ (System/currentTimeMillis) 10000)]
    (loop []
      (cond
        (empty? (ktu/service-processes rdir)) true
        (> (System/currentTimeMillis) deadline) false
        :else (do (Thread/sleep 50) (recur))))))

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
    {:root root :rdir rdir :env {"KIMUN_RESIDENT_DIR" (str rdir)
                                   "XDG_CACHE_HOME" (str (fs/path rdir "cache"))}}))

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
              running (ktu/service-processes rdir)
              st (run-cli root env "resident" "status")]
          (is (= 0 (:exit stop)))
          (is (empty? running) "stop returns once the service ended")
          (is (true? (get-in stop [:json :data :stopped])))
          (is (false? (get-in st [:json :data :running])))))

      (finally
        (tear-down! root rdir)))))

(deftest eval-through-the-resident-keeps-the-warnings-of-the-command
  (let [{:keys [root rdir env]} (setup-project!)]
    (try
      (spit (str (fs/path root "kimun" "door.clj"))
            (str "(ns door)\n"
                 "(relation shuts \"A shuts into B.\")\n"
                 "(shuts Door.Open Door.Closed)\n"))
      (let [r (run-cli root env "eval" "--memory" "(export-check {:hierarchy \"Door\"} \"statechart\")")]
        (is (= 0 (:exit r)) (:err r))
        (is (some #(str/includes? % "door/shuts") (get-in r [:json :warnings])) (:out r)))
      (finally (tear-down! root rdir)))))

(deftest resident-idle-shutdown-and-flock-non-leakage
  (let [{:keys [root rdir env]} (setup-project!)
        idle-env (assoc env "KIMUN_RESIDENT_IDLE_MS" "3000")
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
        (is (gone? rdir) "the service ended on its own")
        (let [st (run-cli root env "resident" "status")]
          (is (false? (get-in st [:json :data :running])))))

      (finally
        (tear-down! root rdir)))))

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
        (tear-down! root rdir)))))

(defn- serve-fake
  "Serves `answer-fn` on `srv` for `:run` ops and `ping` for `:ping` and `:status`, until `srv` closes.
   `answer-fn` returning nil closes the connection without answering."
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
                            (let [req (json/parse-string line true)]
                              (when-let [resp (if (contains? #{"ping" "status"} (:op req)) ping (answer-fn req))]
                                (.write w (str (json/generate-string resp) "\n"))
                                (.flush w))))))
                      (recur)))))]
    (.setDaemon server true)
    (.start server)))

(defn- current-ping
  "The `ping` of a service of this build."
  []
  {:ok true :pid 4242424 :protocol link/protocol-version :build (link/build-id)})

(defn- with-fake-service
  "Binds a fake service of this build (`ping` merged into its ping) at the socket of a
   new project, answering every `:run` with `(answer-fn req)`, calls `f` with
   `{:root :env}` and tears it down."
  ([answer-fn f] (with-fake-service answer-fn f {}))
  ([answer-fn f ping]
   (let [{:keys [root rdir env]} (setup-project!)
         sock (fs/path (:socket (client/runtime-paths (merge (into {} (System/getenv)) env)
                                                      (str (fs/real-path root)))))
         srv (ServerSocketChannel/open StandardProtocolFamily/UNIX)]
     (fs/create-dirs (fs/parent sock))
     (.bind srv (UnixDomainSocketAddress/of (str sock)))
     (serve-fake srv answer-fn (merge (current-ping) ping))
     (try
       (f {:root root :env env})
       (finally
         (.close srv)
         (fs/delete-tree root)
         (fs/delete-tree rdir))))))

(deftest a-sent-request-without-an-answer-is-not-run-again
  (let [runs (atom [])]
    (with-fake-service
      (fn [req] (swap! runs conj (:argv req)) nil)
      (fn [{:keys [root env]}]
        (let [res (run-cli root env "declare" "add" "--to" "kimun/notes.clj" "--context" "desk.notes"
                           "(relation note \"A note.\")")]
          (is (= 70 (:exit res)) (pr-str res))
          (is (= "resident/interrupted" (get-in res [:json :error :type])) (pr-str res))
          (is (str/includes? (str (get-in res [:json :error :message])) "may have run"))
          (is (= 1 (count @runs)) "the request left once")
          (is (not (fs/exists? (fs/path root "kimun" "notes.clj"))) "nothing ran locally"))))))

(deftest a-service-of-another-build-is-replaced
  (let [{:keys [root rdir env]} (setup-project!)]
    (try
      (let [root-real (str (fs/real-path root))
            all-env (merge (into {} (System/getenv)) env)
            paths (client/runtime-paths all-env root-real)
            old (client/spawn-service! root-real paths all-env {:idle-ms 60000 :build "another-build"})
            pid (fn [] (get-in (run-cli root env "resident" "status") [:json :data :pid]))
            _ (loop [n 0]
                (when (and (nil? (pid)) (< n 300))
                  (Thread/sleep 100)
                  (recur (inc n))))]
        (is (= (.pid old) (pid)) "status reports the service without replacing it")
        (let [res (run-cli root env "declare" "read")]
          (is (= 0 (:exit res)) (:err res))
          (is (= 1 (count (get-in res [:json :data :read-propositions])))))
        (is (.waitFor old 10 java.util.concurrent.TimeUnit/SECONDS) "the old service ended")
        (let [new-pid (pid)]
          (is (some? new-pid))
          (is (not= (.pid old) new-pid))
          (is (= (link/build-id) (:build (client/send-request (:socket paths) {:op "ping"}))))))
      (finally
        (tear-down! root rdir)))))

(deftest a-service-recovers-after-the-project-declarations-are-fixed
  ;; 2026-12-14: a resident whose project load fails (`graph/bad-object-kind`) went on
  ;; answering with that failure. Once the declarations are fixed the next command reloads.
  (let [{:keys [root rdir env]} (setup-project!)
        decl (fs/path root "kimun" "tasks.clj")]
    (try
      (spit (str decl) "(ns p)\n(relation isa \"object-only\" {:kind :object})\n(isa (at \"kimun/tasks.clj\") \"a-literal-object\")\n")
      (let [bad (run-cli root env "declare" "read")]
        (is (= 3 (:exit bad)) (pr-str bad))
        (is (= "" (cli-stderr bad)) (pr-str (:err bad)))
        (is (= "graph/bad-object-kind" (get-in bad [:json :error :type])) (pr-str bad)))
      (spit (str decl) "(ns p)\n(relation isa \"A is a B.\")\n(isa a b)\n(isa b a)\n")
      (let [ok (run-cli root env "declare" "read")]
        (is (= 0 (:exit ok)) (pr-str ok))
        (is (= "" (cli-stderr ok)) (pr-str (:err ok)))
        (is (true? (get-in ok [:json :ok])) (pr-str ok)))
      (finally
        (tear-down! root rdir)))))

(deftest resident-status-says-when-the-service-is-of-another-build
  (with-fake-service
    (fn [_] nil)
    (fn [{:keys [root env]}]
      (let [st (run-cli root env "resident" "status")
            data (get-in st [:json :data])]
        (is (= 0 (:exit st)) (pr-str st))
        (is (true? (:running data)) (pr-str data))
        (is (true? (:stale? data)) (pr-str data))))
    {:build "another-build"})
  (with-fake-service
    (fn [_] nil)
    (fn [{:keys [root env]}]
      (let [data (get-in (run-cli root env "resident" "status") [:json :data])]
        (is (true? (:running data)) (pr-str data))
        (is (not (contains? data :stale?)) (pr-str data))))))

(defn- fake-java!
  "A `JAVA_HOME` under `dir` whose `java` says it is `version` and, asked to run anything,
   writes `complaint` to stderr and ends with code 3."
  [dir version complaint]
  (let [java (fs/path dir "bin" "java")]
    (fs/create-dirs (fs/parent java))
    (spit (str java)
          (str "#!/bin/sh\n"
               "if [ \"$1\" = -version ]; then echo 'openjdk version \"" version "\"' >&2; exit 0; fi\n"
               "echo '" complaint "' >&2\nexit 3\n"))
    (fs/set-posix-file-permissions java "rwxr-xr-x")
    (str dir)))

(deftest without-a-service-the-command-fails-and-says-why
  (let [{:keys [root rdir env]} (setup-project!)
        add ["declare" "add" "--to" "kimun/notes.clj" "--context" "desk.notes" "(relation note \"A note.\")"]
        run-with (fn [java-home] (apply run-cli root (assoc env "JAVA_HOME" java-home) add))]
    (try
      (testing "no java"
        (let [res (run-with (str (fs/path rdir "nowhere")))]
          (is (= 7 (:exit res)) (pr-str res))
          (is (= "resident/no-java" (get-in res [:json :error :type])) (pr-str res))
          (is (str/includes? (str (get-in res [:json :error :message])) "needs Java"))))
      (testing "an older java"
        (let [res (run-with (fake-java! (fs/path rdir "old") "17.0.1" "unused"))]
          (is (= "resident/no-java" (get-in res [:json :error :type])) (pr-str res))
          (is (str/includes? (str (get-in res [:json :error :message])) "is Java 17"))))
      (testing "a service that does not start: its error output is told"
        (let [res (run-with (fake-java! (fs/path rdir "broken") "21.0.1" "the jvm said no"))
              message (str (get-in res [:json :error :message]))]
          (is (= 70 (:exit res)) (pr-str res))
          (is (= "resident/unavailable" (get-in res [:json :error :type])) (pr-str res))
          (is (str/includes? message "it ended with code 3") message)
          (is (str/includes? message "the jvm said no") message)))
      (testing "nothing ran locally, and help, version and resident still answer"
        (is (not (fs/exists? (fs/path root "kimun" "notes.clj"))))
        (doseq [argv [["--version"] ["--help"] ["resident" "status"]]]
          (let [res (apply run-cli root (assoc env "JAVA_HOME" "/nonexistent") argv)]
            (is (= 0 (:exit res)) (pr-str res)))))
      (finally
        (tear-down! root rdir)))))

(deftest clients-that-start-together-share-one-service
  (let [{:keys [root rdir env]} (setup-project!)]
    (try
      (let [runs (->> (range 3)
                      (mapv (fn [_] (future (run-cli root env "declare" "read" "--format" "json"))))
                      (mapv deref))]
        (doseq [r runs]
          (is (= 0 (:exit r)) (pr-str r))
          (is (= "" (cli-stderr r)) "none gave up"))
        (is (= 1 (count (ktu/service-processes rdir))) "the ones that lost the lock are gone"))
      (finally (tear-down! root rdir)))))

(deftest a-killed-service-leaves-a-database-that-opens
  (let [{:keys [root rdir env]} (setup-project!)
        eval! #(run-cli root env "eval" "--engine" "database" "(count (q {:r \"desk.tasks/isa\"}))")]
    (try
      (let [before (eval!)]
        (is (= "database" (get-in before [:json :data :backend])) (:err before))
        (doseq [p (ktu/service-processes rdir)]
          (.destroyForcibly ^java.lang.ProcessHandle p))
        (is (gone? rdir))
        (let [after (eval!)]
          (is (= "database" (get-in after [:json :data :backend])) (:err after))
          (is (= 1 (get-in after [:json :data :value])))
          (is (empty? (get-in after [:json :warnings])))))
      (finally (tear-down! root rdir)))))
