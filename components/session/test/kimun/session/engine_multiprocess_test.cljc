(ns kimun.session.engine-multiprocess-test
  "Two processes on one project: Datomic Local lets only one hold the store, so the
   other works in memory and says so, without waiting."
  (:require [kimun.project-session.interface :as project-session]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]
            [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.test :refer [deftest is]]))

(deftest a-held-database-leaves-the-session-in-memory
  (let [proj (str (ktu/temp-dir "kimun-two-proc-"))
        sig (str (ktu/temp-dir "kimun-two-proc-sig-"))]
    (try
      (fs/create-dirs (fs/path proj "kimun"))
      (spit (str (fs/path proj "kimun" "m.clj")) "(ns two.m)\n(relation r \"R\")\n(r a b)\n")
      (let [holder (p/process [(str (fs/path (System/getProperty "java.home") "bin" "java"))
                               "-cp" (System/getProperty "java.class.path") "clojure.main"
                               "test/fixtures/engine/two_processes.clj"
                               (str (fs/path proj ".kimun" "database")) "main" sig]
                              {:out :string :err :string})]
        (loop [n 0]
          (when (and (< n 600) (not (fs/exists? (fs/path sig "ready"))) (.isAlive (:proc holder)))
            (Thread/sleep 100)
            (recur (inc n))))
        (is (fs/exists? (fs/path sig "ready")))
        (try
          (let [{:keys [session warnings]} (project-session/open-project-session proj {:engine :database})]
            (try
              (is (= :memory (project-session/session-backend session)))
              (is (re-find #"working in memory" (str (first warnings))) (pr-str warnings))
              (finally (session/close! session))))
          (finally
            (spit (str (fs/path sig "done")) "")
            (is (zero? (:exit @holder)) (:err @holder)))))
      (finally
        (fs/delete-tree proj)
        (fs/delete-tree sig)))))
