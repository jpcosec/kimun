(ns kimun.cli.changed-test
  "`stores changed --since COMMIT`: git reports changed files since COMMIT
   together with Kernel SDK `(anchors {:path p :since sha})` rows."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.service.in-process :as main]
            [kimun.host.interface :as hash]
            [kimun.test-util.interface :as ktu]))

(def ^:dynamic *p* nil)
(def env {"USER" "tester"})

(defn- run-in [p & argv] (:envelope (main/run (vec argv) env p)))
(defn- run [& argv] (apply run-in *p* argv))
(defn- file [& parts] (str (apply fs/path *p* parts)))
(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r)) (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))
(defn- commit! [msg] (git! *p* "add" "notes" "kimun") (git! *p* "commit" "-qm" msg) (git! *p* "rev-parse" "HEAD"))
(defn- changed [since] (run "stores" "changed" "--since" since))
(defn- by-path [r] (into {} (map (juxt :path identity)) (get-in r [:data :files])))

(def t0 "# Note\n\nUno.\n\nDos.\n\n## Otra\n\nTres.\n")

(defn- setup! [p]
  (fs/create-dirs (str p "/notes"))
  (fs/create-dirs (str p "/kimun"))
  (git! p "init" "-q") (git! p "config" "user.email" "t@e") (git! p "config" "user.name" "t")
  (spit (str p "/notes/plain.md") t0)
  (spit (str p "/notes/other.md") "# Otro\n\nAlgo.\n")
  (spit (str p "/kimun/rules.clj")
        (str "(ns s.rules)\n"
             "(relation supports \"supports\")\n"
             "(supports claim (at \"notes/plain.md\" [\"Note\"] {:type :paragraph :n 2}))\n")))

(use-fixtures :each
  (fn [f]
    (let [p (str (ktu/temp-dir "kimun-changed-"))]
      (try (binding [*p* p] (setup! p) (f)) (finally (fs/delete-tree p))))))

(deftest nothing-changed-is-empty
  (let [x (commit! "base")
        r (changed x)]
    (is (true? (:ok r)) (pr-str r))
    (is (= x (get-in r [:data :since])))
    (is (= [] (get-in r [:data :files])))
    (is (false? (get-in r [:data :dirty])))))

(deftest changed-reports-git-files-and-anchors
  (let [x (commit! "base")]
    (spit (file "notes" "plain.md") (str/replace t0 "Tres." "Tres, editado."))
    (spit (file "notes" "other.md") "# Otro\n\nAlgo mas.\n")
    (spit (file "notes" "nuevo.md") "# Nuevo\n")
    (let [r (changed x)
          m (by-path r)]
      (is (true? (:ok r)) (pr-str r))
      (is (= #{"notes/plain.md" "notes/other.md" "notes/nuevo.md"} (set (keys m))))
      (is (= 1 (count (get-in m ["notes/plain.md" :anchors]))))
      (is (empty? (get-in m ["notes/other.md" :anchors])))
      (is (empty? (get-in m ["notes/nuevo.md" :anchors])))
      (is (true? (get-in r [:data :dirty]))))))

(defn- git-state []
  {:status (git! *p* "status" "--porcelain")
   :head (git! *p* "rev-parse" "HEAD")
   :stash (git! *p* "stash" "list")
   :refs (git! *p* "for-each-ref")
   :index (hash/sha256-hex (fs/read-all-bytes (str (fs/path *p* ".git" "index"))))})

(deftest read-only-never-touches-git-or-writes-kimun
  (let [x (commit! "base")]
    (spit (file "notes" "plain.md") (str/replace t0 "Dos." "Dos, editado."))
    (let [g0 (git-state)
          r (changed x)]
      (is (true? (:ok r)))
      (is (= g0 (git-state)))
      (is (not (fs/exists? (file ".kimun")))))))

(deftest not-a-git-repository
  (let [p (str (ktu/temp-dir "kimun-changed-nogit-"))]
    (try
      (fs/create-dirs (str p "/notes"))
      (fs/create-dirs (str p "/kimun"))
      (spit (str p "/notes/a.md") t0)
      (spit (str p "/kimun/r.clj") "(ns s.r)\n(relation supports \"s\")\n(supports c (at \"notes/a.md\" [\"Note\"] {:type :paragraph :n 1}))\n")
      (let [strip #(dissoc (:data %) :observed-at)
            s0 (run-in p "stores" "sense")
            r (run-in p "stores" "changed" "--since" "HEAD")
            s1 (run-in p "stores" "sense")]
        (is (true? (:ok s0)))
        (is (false? (:ok r)))
        (is (= "git/not-a-repository" (get-in r [:error :type])) (pr-str r))
        (is (= (strip s0) (strip s1))))
      (finally (fs/delete-tree p)))))
