(ns kimun.project-session.eval-test
  "Evaluating forms in a throwaway session of a project."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.source-reading.interface.sdk :as support-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private sdk
  "The SDK of the sessions under test: the functions the evaluated forms name."
  (sdk-compose/compose [support-sdk/group] {}))

(defn- git!
  [dir & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str dir)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git " (str/join " " args) " failed: " (:err r)) {})))
    (str/trim (str (:out r)))))

(defn- write!
  [dir rel text]
  (let [f (fs/path dir rel)]
    (some-> (fs/parent f) fs/create-dirs)
    (spit (str f) text)))

(defn- repo!
  "A throwaway git repo with one commit; returns `[dir sha]`."
  [dir]
  (git! dir "init" "-q")
  (git! dir "config" "user.email" "tester@example.com")
  (git! dir "config" "user.name" "tester")
  (write! dir "kimun/app.clj" "(ns app)\n(relation depends-on \"A depends on B.\")\n(depends-on svc.web svc.api)\n")
  (write! dir "docs/a.md" "# A\n")
  (git! dir "add" "-A")
  (git! dir "commit" "-qm" "init")
  [dir (git! dir "rev-parse" "HEAD")])

(deftest eval-ro-evaluates-in-a-read-only-session
  (let [root (str (ktu/temp-dir "kimun-evalro-"))]
    (is (= [3] (project-session/eval-ro sdk root '(+ 1 2))))))

(deftest eval-ro-reads-the-project-and-writes-nothing
  (let [[dir _] (repo! (ktu/temp-dir "kimun-ops-evalro-"))]
    (is (= [3] (project-session/eval-ro sdk dir '(+ 1 2))))
    (is (= {:term "svc.api"} (-> (project-session/eval-ro sdk dir '(about "svc.web")) first :results first :other))
        "the project's declarations are what the evaluation reads")
    (is (not (fs/exists? (fs/path dir ".kimun"))) "no pointer is created by reading")))
