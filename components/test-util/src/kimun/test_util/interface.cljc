(ns kimun.test-util.interface
  "Temporary directories and files for the test suites, all inside the run's own root."
  (:require [kimun.test-util.core :as core]))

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
