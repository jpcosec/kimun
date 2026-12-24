(ns kimun.command.commands.edit-test
  "K3: `kimun edit FILE --edits EDN|-f FILE --expected-hash H` over the SDK
   `edit-file!`: inline and file edits, hash required, typed failures."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.test-util.interface :as ktu]))

(defn- run* [dir argv]
  (:envelope (command/run argv {"USER" "tester"} (str dir) test-sdk/base)))

(defn- hash-of [dir path]
  (get-in (run* dir ["eval" "--" (str "(decompose-doc " (pr-str path) ")")])
          [:data :value :content-hash]))

(deftest edit-command-inline-edits-and-file-edits
  (let [dir (ktu/temp-dir "kimun-k3-cli-")]
    (spit (str (fs/path dir "guide.md")) "# G\n\nalpha\nbeta\n")
    (let [h (hash-of dir "guide.md")
          env (run* dir ["edit" "guide.md" "--edits" "[{:old \"alpha\" :new \"ALPHA\"}]"
                         "--expected-hash" h "--actor" "alice" "--group" "k3"])]
      (is (true? (:ok env)) (pr-str env))
      (is (= "edit" (:command env)))
      (is (= [:exact] (mapv keyword (get-in env [:data :matchers]))))
      (is (some? (get-in env [:data :activity :id])))
      (is (= "alice" (get-in env [:data :activity :actor])))
      (is (= "# G\n\nALPHA\nbeta\n" (slurp (str (fs/path dir "guide.md"))))))
    (testing "-f reads the edits from a file"
      (spit (str (fs/path dir "edits.edn")) "[{:old \"beta\" :new \"BETA\"}]")
      (let [h (hash-of dir "guide.md")
            env (run* dir ["edit" "guide.md" "-f" "edits.edn" "--expected-hash" h])]
        (is (true? (:ok env)) (pr-str env))
        (is (= "# G\n\nALPHA\nBETA\n" (slurp (str (fs/path dir "guide.md")))))))))

(deftest edit-command-requires-the-hash-and-fails-typed
  (let [dir (ktu/temp-dir "kimun-k3-cli-")]
    (spit (str (fs/path dir "guide.md")) "alpha\n")
    (testing "no --expected-hash is usage (6) and writes nothing"
      (let [env (run* dir ["edit" "guide.md" "--edits" "[{:old \"alpha\" :new \"x\"}]"])]
        (is (= 6 (:exit env)))
        (is (= "cli/usage" (get-in env [:error :type]))))
      (is (= "alpha\n" (slurp (str (fs/path dir "guide.md"))))))
    (testing "a stale hash is authoring/conflict (4) and writes nothing"
      (let [env (run* dir ["edit" "guide.md" "--edits" "[{:old \"alpha\" :new \"x\"}]"
                           "--expected-hash" "deadbeef"])]
        (is (= 4 (:exit env)) (pr-str env))
        (is (= "authoring/conflict" (get-in env [:error :type]))))
      (is (= "alpha\n" (slurp (str (fs/path dir "guide.md"))))))
    (testing "a missing old text is edit/missing (1) naming the edit"
      (let [h (hash-of dir "guide.md")
            env (run* dir ["edit" "guide.md" "--edits" "[{:old \"alpha\" :new \"x\"} {:old \"nope\" :new \"y\"}]"
                           "--expected-hash" h])]
        (is (= 1 (:exit env)) (pr-str env))
        (is (= "edit/missing" (get-in env [:error :type])))
        (is (= 1 (get-in env [:error :data :edit]))))
      (is (= "alpha\n" (slurp (str (fs/path dir "guide.md"))))
          "atomic: the first edit was not written either"))
    (testing "bad EDN is usage"
      (let [env (run* dir ["edit" "guide.md" "--edits" "[{:old" "--expected-hash" "x"])]
        (is (= 6 (:exit env)))
        (is (str/includes? (get-in env [:error :message]) "EDN"))))))
