(ns kimun.cli.include-test
  "Tests of the `kimun include` group (docs/v2/13) on a throwaway git repo:
   clean check, undeclared/staged documents rejected, idempotent .gitignore block,
   and the chained pre-commit hook."
  (:require [kimun.test-util.interface :as ktu] [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [kimun.service.in-process :as main]))

(def ^:dynamic *repo* nil)

(def ^:private model-text
  (str "{:base []\n"
       " :fields\n"
       " [{:description \"Name.\" :name \"name\" :py/annotation \"<class 'str'>\" :required true :type :string}\n"
       "  {:description \"Body.\" :name \"body\" :py/annotation \"<class 'str'>\" :required true :type :string}]\n"
       " :model/name \"TestDoc\"\n"
       " :model/version 1\n"
       " :semantics {\"type\" [\"test\"] \"workspace\" [\"test\"]}\n"
       " :template \"---\\nid: \u2e22rev\u2022name\u2e25\\n---\\n\\n# Title\\n\\n## Body\\n\\n\u2e22rev\u2022body\u2e25\\n\"}\n"))

(def ^:private doc-a
  (str "---\nid: N\n---\n\n# Title\n\n## Body\n\nB\n"))

(def ^:private include-text
  (str "{:include/version 1\n"
       " :models [\"models/*.edn\"]\n"
       " :documents [{:glob \"docs/**/*.md\" :model \"TestDoc\"}]\n"
       " :exclude [\"docs/skip.md\"]}\n"))

(defn- git!
  "Runs `git ARGS…` in `dir`, raising on failure."
  [dir & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str dir)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git " (str/join " " args) " failed: " (:err r)) {})))
    r))

(defn- write! [dir rel text]
  (let [f (fs/path dir rel)]
    (some-> (fs/parent f) fs/create-dirs)
    (spit (str f) text)))

(defn- run-include [& argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str *repo*))))

(defn- setup! [d]
  (git! d "init" "-q")
  (git! d "config" "user.email" "tester@example.com")
  (git! d "config" "user.name" "tester")
  (write! d "models/TestDoc.edn" model-text)
  (write! d "docs/a.md" doc-a)
  (write! d "kimun.include.edn" include-text)
  (git! d "add" "models/TestDoc.edn" "docs/a.md" "kimun.include.edn")
  (git! d "commit" "-qm" "init")
  ;; tracked later, in the tests that need it: an excluded document is a file the
  ;; declaration does not manage, so committing it would (correctly) be drift
  (write! d "docs/skip.md" "# skipped\n"))

(use-fixtures :each
  (fn [f]
    (let [d (ktu/temp-dir "kimun-include-")]
      (try (setup! d) (binding [*repo* d] (f)) (finally (fs/delete-tree d))))))

(deftest check-is-clean-without-store
  (let [c (run-include "include" "check")]
    (is (:ok c) (pr-str c))
    (is (every? zero? (vals (get-in c [:data :findings]))))))

(deftest staged-excluded-document-is-not-a-finding
  (git! *repo* "add" "docs/skip.md")
  (let [c (run-include "include" "check" "--staged")]
    (testing "an excluded path is explicitly not a kimun document, tracked or staged"
      (is (:ok c) (pr-str c)))))

(deftest tracked-file-under-a-managed-glob-is-a-finding
  (testing "a tracked path under a managed glob, neither declared nor excluded, drifts"
    (write! *repo* "docs/ghost.md" "# ghost\n")
    (git! *repo* "add" "-f" "docs/ghost.md")
    (git! *repo* "commit" "-qm" "ghost")
    (fs/delete (fs/path *repo* "docs/ghost.md"))
    (let [c (run-include "include" "check")]
      (is (false? (:ok c)))
      (is (= ["docs/ghost.md"] (get-in c [:error :data :paths :tracked-undeclared]))))))

(deftest gitignore-is-idempotent-and-preserves-foreign-lines
  (write! *repo* ".gitignore" "foreign/\n*.tmp\n")
  (let [r1 (run-include "include" "gitignore" "--write")
        c1 (slurp (str (fs/path *repo* ".gitignore")))
        r2 (run-include "include" "gitignore" "--write")
        c2 (slurp (str (fs/path *repo* ".gitignore")))]
    (is (:ok r1) (pr-str r1))
    (is (:ok r2) (pr-str r2))
    (testing "idempotent, foreign lines kept, exactly one managed block"
      (is (= c1 c2))
      (is (str/includes? c1 "foreign/"))
      (is (str/includes? c1 "*.tmp"))
      (is (str/includes? c1 "!models/*.edn"))
      (is (str/includes? c1 "!docs/**/*.md"))
      (is (= 1 (count (re-seq #"# >>> kimun include \(managed\) >>>" c1)))))))

(deftest hook-install-chains-an-existing-hook
  (let [hp (fs/path *repo* ".git/hooks/pre-commit")]
    (write! *repo* ".git/hooks/pre-commit" "#!/bin/sh\necho foreign\n")
    (fs/set-posix-file-permissions hp "rwxr-xr-x")
    (let [r (run-include "include" "hook" "--install")
          prev (fs/path (str hp ".kimun-prev"))]
      (is (:ok r) (pr-str r))
      (is (fs/exists? prev))
      (is (str/includes? (slurp (str prev)) "echo foreign"))
      (is (str/includes? (slurp (str hp)) "# kimun include hook (managed)"))
      (is (str/includes? (slurp (str hp)) "include check --staged"))
      (is (fs/executable? hp))
      (testing "installing again is idempotent; uninstall restores the chained hook"
        (is (:ok (run-include "include" "hook" "--install")))
        (is (:ok (run-include "include" "hook" "--uninstall")))
        (is (str/includes? (slurp (str hp)) "echo foreign"))
        (is (not (fs/exists? prev)))))))
