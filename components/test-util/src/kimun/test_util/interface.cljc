(ns kimun.test-util.interface
  "Temporary directories and files for the test suites, all inside the run's own root, and
   the services a test starts."
  (:require [kimun.test-util.core :as core]
            [kimun.test-util.service :as service]))

(defn root
  "The temp root of this test run."
  []
  (core/root))

(defn temp-dir
  "A fresh directory inside this run's temp root, named with `prefix`."
  ([] (core/temp-dir))
  ([prefix] (core/temp-dir prefix)))

(defn temp-file
  "A fresh file inside this run's temp root: `prefix` and optional `suffix`."
  ([prefix] (core/temp-file prefix))
  ([prefix suffix] (core/temp-file prefix suffix)))

(defn project-classpath
  "Classpath of the sources project `kimun` includes, for tests that start or pack a `bb` of
   their own."
  []
  (core/project-classpath))

(defn service-processes
  "The live processes of services whose arguments name resident directory `dir`."
  [dir]
  (service/processes dir))

(defn stop-services!
  "Stops every service of resident directory `dir`; true when all ended on their own."
  [dir]
  (service/stop! dir))

(defn with-service-dir
  "Calls `(f dir)` with a fresh `KIMUN_RESIDENT_DIR` for whatever may launch a service, then
   stops its services and deletes it."
  [f]
  (service/call-with-dir f))
