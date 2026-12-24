(ns kimun.code-mode.process
  "The time limits of a Code Mode worker process and how it is shut down."
  (:require [clojure.string :as str]
            [kimun.code-mode.code-mode :as code-mode])
  (:import [java.lang ProcessHandle]
           [java.util.concurrent TimeUnit]))

(def timeout-env-var
  "Environment variable overriding the default Code Mode worker timeout (ms)."
  "KIMUN_CODE_MODE_TIMEOUT_MS")

(def startup-timeout-ms
  "Milliseconds the worker may take to load its code, before the evaluation timeout starts."
  60000)

(defn timeout-ms-of
  "The evaluation timeout in ms of the environment `env`: `timeout-env-var` when set, else the
   default; nil when the variable is not a positive integer."
  [env]
  (if-let [v (get env timeout-env-var)]
    (let [n (try (Long/parseLong (str/trim (str v))) (catch NumberFormatException _ nil))]
      (when (and n (pos? n))
        n))
    code-mode/default-timeout-ms))

(defn kill-process-tree!
  "Forcibly destroys all descendants of `proc` and `proc` itself, waiting for exit."
  [^Process proc]
  (let [descendants (vec (iterator-seq (.iterator (.descendants (.toHandle proc)))))]
    (doseq [^ProcessHandle h descendants]
      (try (.destroyForcibly h) (catch Throwable _ nil)))
    (.destroyForcibly proc)
    (try (.waitFor proc 2000 TimeUnit/MILLISECONDS) (catch Throwable _ nil))
    (doseq [^ProcessHandle h descendants]
      (try (.get (.onExit h) 200 TimeUnit/MILLISECONDS) (catch Throwable _ nil)))))
