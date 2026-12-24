(ns kimun.cli.sense-test
  "`kimun stores sense [--once]` and `kimun stores health` over project
   declarations and Kernel SDK certainty/consequences/anchors without a store."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.out.interface.out :as out]
            [kimun.test-util.interface :as ktu]))

(def env {"USER" "tester"})

(defn- run [cwd & argv] (:envelope (main/run argv env cwd)))
(defn- file [p & parts] (str (apply fs/path p parts)))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- project
  "A store-free git project declaring a proposition supported by an anchored section of `login.md`."
  []
  (let [p (str (ktu/temp-dir "kimun-sense-"))]
    (fs/create-dirs (file p "kimun"))
    (spit (file p "login.md") "# Login\n\n## Status\n\nopen\n")
    (spit (file p "kimun" "rules.clj")
          (str "(ns s.rules)\n"
               "(relation supports \"supports\")\n"
               "(supports claim (at \"login.md\" [\"Login\" \"Status\"] {:type :paragraph :n 1}))\n"))
    (git! p "init" "-q") (git! p "config" "user.email" "t@e") (git! p "config" "user.name" "t")
    (git! p "add" "-A") (git! p "commit" "-qm" "base")
    p))

(defn- sense [p & argv]
  (:data (apply run p "stores" "sense" argv)))

(defn- health [p]
  (:data (run p "stores" "health")))

(deftest one-observation-is-ok-and-writes-nothing
  (let [p (project)
        data (sense p "--once")
        h (health p)]
    (is (= :once (:mode data)))
    (is (string? (:observed-at data)))
    (is (= {"claim" :firm} (:certainty data)))
    (is (vector? (:consequences data)))
    (is (= "ok" (:verdict h)))
    (is (= "ok" (:status h)))
    (is (= {:moved [] :loose [] :missing []} (select-keys h [:moved :loose :missing])))
    (is (not (fs/exists? (file p ".kimun"))) "observation never creates .kimun/")))

(deftest loose-and-missing-anchors-drive-health-verdicts
  (testing "loose anchor (edited paragraph relative to HEAD) -> degraded"
    (let [p (project)]
      (spit (file p "login.md") "# Login\n\n## Status\n\nclosed\n")
      (let [h (health p)]
        (is (= "degraded" (:verdict h)))
        (is (= "degraded" (:status h)))
        (is (or (seq (:moved h)) (seq (:loose h)))))))
  (testing "missing source -> needs-human"
    (let [p (project)]
      (fs/delete (file p "login.md"))
      (let [h (health p)
            s (sense p "--once")]
        (is (= "needs-human" (:verdict h)))
        (is (= "needs-human" (:status h)))
        (is (= 1 (count (:missing h))))
        (is (some? (:certainty s)))))))

(deftest json-output-is-machine-readable
  (let [p (project)
        e (run p "stores" "sense" "--once")
        j (json/parse-string (out/emit e "json") true)]
    (is (true? (:ok j)))
    (is (= "stores sense" (:command j)))
    (is (= "once" (get-in j [:data :mode])))
    (is (map? (get-in j [:data :certainty])))
    (is (vector? (get-in j [:data :consequences])))))
