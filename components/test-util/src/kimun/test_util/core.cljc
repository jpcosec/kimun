(ns kimun.test-util.core
  "Helpers shared by the test suites. Every test temporary lives inside the
   run's own root so a run deletes only its own temporaries: `bb test` creates
   one root per run, points `kimun.test.tmp` at it and removes it at the end.
   Without that property (a direct `bb -e (t/run-tests …)`) `root` creates one
   root for the process under the system temp dir and deletes it when the
   process exits, so ad-hoc runs leave nothing behind; `KIMUN_TEST_TMP`
   overrides it (and is then the caller's to delete)."
  (:require [babashka.fs :as fs]))

(def ^:private process-root
  "A temp root owned by this process, created on first use and deleted when the
   process exits (the fallback when no run root is given)."
  (delay (let [r (str (fs/create-temp-dir {:prefix "kimun-adhoc-"}))]
           (.addShutdownHook (Runtime/getRuntime) (Thread. #(fs/delete-tree r)))
           r)))

(defn root
  "The temp root of this test run: the `kimun.test.tmp` system property (set by
   `bb test`, which deletes it), else `$KIMUN_TEST_TMP` (the caller deletes it),
   else a root owned and deleted by this process."
  []
  (let [r (or (System/getProperty "kimun.test.tmp")
              (System/getenv "KIMUN_TEST_TMP")
              @process-root)]
    (fs/create-dirs r)
    (str r)))

(defn temp-dir
  "A fresh directory inside this run's temp root, named with `prefix`."
  ([] (temp-dir "kimun-"))
  ([prefix] (str (fs/create-temp-dir {:dir (root) :prefix prefix}))))

(defn java-home
  "The home of the `java` on PATH, its links followed."
  []
  (str (fs/parent (fs/parent (fs/canonicalize (fs/which "java"))))))

(defn temp-file
  "A fresh file inside this run's temp root: `prefix` and optional `suffix`."
  ([prefix] (str (fs/create-temp-file {:dir (root) :prefix prefix})))
  ([prefix suffix] (str (fs/create-temp-file {:dir (root) :prefix prefix :suffix suffix}))))
