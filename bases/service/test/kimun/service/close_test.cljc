(ns kimun.service.close-test
  "A service that ends closes the databases of its sessions, and one that reopens
   them keeps no query view of the ones it replaced."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [kimun.database.interface :as database]
            [kimun.graph-query.interface :as gq]
            [kimun.service.core :as service]
            [kimun.service-link.interface :as link]
            [kimun.test-util.interface :as ktu])
  (:import [java.nio.channels FileChannel]
           [java.nio.file OpenOption StandardOpenOption]))

(defn- ask
  "The answer of the service at `socket` to the request `req`, waiting for it to listen:
   a cold JVM takes over a minute on a busy machine."
  [socket req]
  (let [deadline (+ (System/currentTimeMillis) 180000)]
    (loop []
      (or (try (link/send-request (str socket) req)
               (catch Exception e
                 (when (< deadline (System/currentTimeMillis)) (throw e))))
          (do (Thread/sleep 20) (recur))))))

(defn- closed-by
  "How many databases a service of a project closes when `end!` of its socket makes it
   end, after it ran one command over its database."
  [idle-ms end!]
  (let [root (ktu/temp-dir "kimun-close-")
        rdir (ktu/temp-dir "kc-")
        socket (str (fs/path rdir "s"))
        closed (atom 0)
        close database/close!]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (spit (str (fs/path root "kimun" "m.clj"))
            "(ns eng.m)\n(relation isa \"A is a B.\")\n(isa a B)\n")
      (with-redefs [database/close! (fn [conn] (swap! closed inc) (close conn))]
        (let [running (future (service/serve-loop {:root (str root) :socket-path socket
                                                   :lock-path (str (fs/path rdir "l"))
                                                   :idle-ms idle-ms :build "test"}))
              ran (ask socket {:op "run" :cwd (str root) :env {}
                               :argv ["eval" "--engine" "database" "(d-backend)"]})]
          (is (= 0 (:exit ran)) (:output ran))
          (is (= "database" (get-in (json/parse-string (:output ran) true) [:data :backend])) (:output ran))
          (is (= 0 @closed) "open while the service lives")
          (end! socket)
          (is (= 0 (deref running 30000 :still-running)))
          @closed))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(deftest a-service-that-ends-closes-its-databases
  (testing "when stopped"
    (is (= 1 (closed-by 60000 #(ask % {:op "stop"})))))
  (testing "when idle"
    (is (= 1 (closed-by 2000 (fn [_]))))))

(defn- used-heap []
  (System/gc)
  (- (.totalMemory (Runtime/getRuntime)) (.freeMemory (Runtime/getRuntime))))

(deftest reopening-a-session-keeps-no-view-of-the-former-one
  (let [root (ktu/temp-dir "kimun-views-")
        rdir (ktu/temp-dir "kv-")
        socket (str (fs/path rdir "s"))
        before (gq/open-databases)
        declare! (fn [n]
                   (spit (str (fs/path root "kimun" "m.clj"))
                         (str "(ns eng.m)\n(relation isa \"A is a B.\")\n"
                              (apply str (for [i (range n)] (str "(isa a" i " B)\n"))))))
        answered (fn []
                   (let [ran (ask socket {:op "run" :cwd (str root) :env {}
                                          :argv ["eval" "(count (d-q '[:find ?p :where [?p :prop/r _]]))"]})]
                     (is (= 0 (:exit ran)) (:output ran))
                     (get-in (json/parse-string (:output ran) true) [:data :value])))]
    (try
      (fs/create-dirs (fs/path root "kimun"))
      (declare! 1)
      (let [running (future (service/serve-loop {:root (str root) :socket-path socket
                                                 :lock-path (str (fs/path rdir "l"))
                                                 :idle-ms 60000 :build "test"}))]
        (is (= 1 (answered)))
        (is (= (inc before) (gq/open-databases)))
        (let [reopened (fn [n] (declare! n) (is (= n (answered))) (is (= (inc before) (gq/open-databases))))
              _ (run! reopened (range 2 5))
              early (used-heap)]
          (run! reopened (range 5 15))
          (is (< (- (used-heap) early) (* 60 1024 1024)) "the heap does not grow with every reopening"))
        (ask socket {:op "stop"})
        (is (= 0 (deref running 30000 :still-running)))
        (is (= before (gq/open-databases))))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))

(defn- service-process
  "A service of `root` in a JVM of its own."
  [root socket lock]
  (-> (ProcessBuilder. ^java.util.List
                       [(str (fs/path (System/getProperty "java.home") "bin" "java"))
                        "-cp" (System/getProperty "java.class.path") "clojure.main" "-m" "kimun.service.core"
                        "--root" (str root) "--socket" (str socket) "--lock" (str lock) "--build" "test"])
      (.inheritIO)
      (.start)))

(defn- ends-within? [^Process p seconds]
  (.waitFor p seconds java.util.concurrent.TimeUnit/SECONDS))

(deftest the-next-service-waits-for-one-that-is-still-writing
  (let [root (ktu/temp-dir "kimun-next-")
        rdir (ktu/temp-dir "kn-")
        socket (fs/path rdir "s")
        lock (fs/path rdir "l")
        ending (fs/path rdir "l.ending")]
    (try
      (with-open [ch (FileChannel/open (.toPath (fs/file lock))
                                       (into-array OpenOption [StandardOpenOption/CREATE
                                                               StandardOpenOption/WRITE]))]
        (let [held (.lock ch)]
          (testing "one that runs keeps the next one out"
            (let [p (service-process root socket lock)]
              (is (ends-within? p 180))
              (is (= 4 (.exitValue p)))))
          (testing "one that is ending is waited for"
            (spit (str ending) "")
            (let [p (service-process root socket lock)]
              (try
                (is (not (ends-within? p 15)) "waiting for the lock")
                (.release held)
                (is (:ok (ask socket {:op "ping"})))
                (is (not (fs/exists? ending)))
                (ask socket {:op "stop"})
                (is (ends-within? p 30))
                (is (not (fs/exists? ending)))
                (finally (.destroyForcibly p)))))))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree rdir)))))
