(ns kimun.test-util.service
  "The services a test starts: each test that can launch one gives its clients a
   `KIMUN_RESIDENT_DIR` of its own and stops what runs there when it ends."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.service-link.interface :as link]
            [kimun.test-util.core :as core]))

(defn processes
  "The live processes of services whose arguments name directory `dir`."
  [dir]
  (->> (iterator-seq (.iterator (java.lang.ProcessHandle/allProcesses)))
       ;; /proc, whole: a JVM's classpath pushes the socket past what ProcessHandle keeps
       (filter (fn [^java.lang.ProcessHandle h]
                 (try (let [cmd (slurp (str "/proc/" (.pid h) "/cmdline"))]
                        (and (str/includes? cmd (str dir))
                             (str/includes? cmd "kimun.service.core")))
                      (catch Exception _ false))))
       vec))

(defn- ended?
  "True when no process of a service under `dir` is left within a minute: on a loaded machine
   one takes up to nine seconds to close (2026-12-25), and what is checked is that it ends."
  [dir]
  (let [deadline (+ (System/currentTimeMillis) 60000)]
    (loop []
      (cond
        (empty? (processes dir)) true
        (> (System/currentTimeMillis) deadline) false
        :else (do (Thread/sleep 50) (recur))))))

(defn stop!
  "Stops every service under `dir`, killing what does not end. True when all ended on their
   own."
  [dir]
  (when (fs/exists? dir)
    (doseq [socket (fs/glob dir "kimun-resident/*/s")]
      (try (link/send-request (str socket) {:op "stop"}) (catch Exception _ nil))))
  (let [ended (ended? dir)]
    (doseq [^java.lang.ProcessHandle h (processes dir)] (.destroyForcibly h))
    ended))

(defn call-with-dir
  "Calls `(f dir)` with a fresh resident directory, then stops its services and deletes it."
  [f]
  (let [dir (core/temp-dir "kr-")]
    (try (f dir)
         (finally
           (stop! dir)
           (fs/delete-tree dir)))))
