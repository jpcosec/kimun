(ns kimun.cli.include-hook-test
  "`kimun include hook --install|--uninstall`: the managed pre-commit hook is a **shell**
   script, so it must call `git` and the project's `kimun`, never this namespace's Clojure
   aliases (it used to interpolate `ops-include/git`, which is not a command) and never a
   `bin/kimun` only a kimun checkout has."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(defn- run [dir & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str dir))))

(defn- project! []
  (let [dir (ktu/temp-dir "kimun-include-hook-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun.include.edn")) "{:include/version 1 :models [] :documents []}\n")
    (process/shell {:dir (str dir) :out :string :err :string} "git" "init" "-q")
    dir))

(defn- hook-file [dir]
  (fs/path dir ".git" "hooks" "pre-commit"))

(deftest the-hook-is-a-shell-script-that-calls-git-and-a-real-kimun
  (let [dir (project!)
        e (run dir "include" "hook" "--install")]
    (is (true? (:ok e)) (pr-str e))
    (is (true? (get-in e [:data :installed])))
    (let [text (slurp (str (hook-file dir)))]
      (testing "no Clojure alias leaks into /bin/sh"
        (is (not (str/includes? text "ops-include/git"))
            "`ops-include/git` is a namespace alias, not a command: the hook failed with 127"))
      (testing "git is what it calls"
        (is (str/includes? text "$(git rev-parse --show-toplevel)")))
      (testing "the binary is found without a kimun checkout"
        (is (str/includes? text "command -v kimun"))
        (is (str/includes? text "KIMUN_BIN")))
      (testing "and it runs the check the hook is for"
        (is (str/includes? text "include check --staged"))))))

(deftest the-installed-hook-runs-and-uses-kimun-bin
  (let [dir (project!)
        stub (str (fs/path dir "kimun-stub"))
        _ (spit stub "#!/bin/sh\necho \"called $@\"\n")
        _ (fs/set-posix-file-permissions stub "rwxr-xr-x")
        _ (run dir "include" "hook" "--install")
        r (process/shell {:dir (str dir) :out :string :err :string :continue true
                          :extra-env {"KIMUN_BIN" stub}}
                         "sh" (str (hook-file dir)))]
    (is (zero? (:exit r)) (str (:err r)))
    (is (str/includes? (:out r) "called include check --staged") (str (:out r)))))

(deftest uninstall-removes-only-its-own-hook
  (let [dir (project!)]
    (run dir "include" "hook" "--install")
    (is (fs/exists? (hook-file dir)))
    (let [e (run dir "include" "hook" "--uninstall")]
      (is (true? (:ok e)))
      (is (false? (get-in e [:data :installed])))
      (is (not (fs/exists? (hook-file dir)))))
    (testing "a foreign hook is left alone"
      (spit (str (hook-file dir)) "#!/bin/sh\nexit 0\n")
      (fs/set-posix-file-permissions (hook-file dir) "rwxr-xr-x")
      (let [e (run dir "include" "hook" "--uninstall")]
        (is (false? (get-in e [:data :installed])))
        (is (str/includes? (slurp (str (hook-file dir))) "exit 0"))))))
