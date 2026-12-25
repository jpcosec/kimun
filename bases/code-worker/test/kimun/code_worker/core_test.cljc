(ns kimun.code-worker.core-test
  "The worker as a process: the request on stdin, `ready` and the envelope on stdout."
  (:require [babashka.process :as process]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [kimun.host.interface :as host]))

(defn- worker
  "Runs the worker with `request` on stdin: its exit code, first line and envelope."
  [request]
  (let [{:keys [exit out]} @(process/process (host/launch-command 'kimun.code-worker.core [])
                                             {:in request :out :string :err :string})
        [ready envelope] (str/split-lines out)]
    {:exit exit :ready ready :envelope (edn/read-string envelope)}))

(deftest answers-ready-and-then-the-envelope-of-the-evaluation
  (let [{:keys [exit ready envelope]} (worker (pr-str {:code "(+ 1 2)" :cwd "." :env {}}))]
    (is (= 0 exit))
    (is (= "ready" ready))
    (is (true? (:ok envelope)))))

(deftest a-request-that-is-not-edn-is-a-failure-envelope
  (let [{:keys [exit ready envelope]} (worker "{:code")]
    (is (= "ready" ready))
    (is (= "code-mode/syntax" (get-in envelope [:error :type])))
    (is (= (:exit envelope) exit))))
