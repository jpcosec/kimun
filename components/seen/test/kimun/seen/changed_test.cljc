(ns kimun.seen.changed-test
  "Tests of `kimun.seen.core`: the `.kimun/seen.edn` pointer, `changed-data` over git,
   `write-project-file!` confinement and `eval-ro`."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.seen.core :as stores]
            [kimun.source-reading.interface.sdk :as support-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private sdk
  "The SDK of the sessions under test: the functions the evaluated forms name."
  (sdk-compose/compose [support-sdk/group] {}))

(defn- git! [d & args]
  (let [r (apply process/shell {:out :string :err :string :continue true :dir (str d)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git failed: " (:err r)) {:args args})))
    (str/trim (:out r))))

(defn- repo!
  "A temp git repo with one commit; returns `[root dir-sha]`."
  []
  (let [root (str (ktu/temp-dir "kimun-stores-"))]
    (fs/create-dirs (fs/path root "kimun"))
    (fs/create-dirs (fs/path root "docs"))
    (spit (str (fs/path root "kimun" "a.clj"))
          (str "(ns a)\n(relation depends-on \"d\")\n"
               "(depends-on a/b c/d)\n"
               "(depends-on x (at \"docs/a.md\"))\n"))
    (spit (str (fs/path root "docs" "a.md")) "# A\n\nBody.\n")
    (git! root "init" "-q")
    (git! root "config" "user.email" "t@e")
    (git! root "config" "user.name" "tester")
    (git! root "add" "-A")
    (git! root "commit" "-qm" "init")
    [root (git! root "rev-parse" "HEAD")]))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest seen-dir-chooses-the-pointer-directory
  (let [root (str (ktu/temp-dir "kimun-sdir-"))
        abs #(str (fs/path root %))]
    (is (= (str (fs/path root ".kimun")) (stores/seen-dir root {} {})))
    (is (= (abs "s") (stores/seen-dir root {:store (abs "s")} {})))
    (is (= (abs "e") (stores/seen-dir root {} {"KIMUN_STORE" (abs "e")})))
    (is (= (abs "o") (stores/seen-dir root {:store (abs "o")} {"KIMUN_STORE" (abs "e")}))
        "the option wins over the environment")))

(deftest pointer-moves-and-reports-behind
  (let [[root first-sha] (repo!)
        sdir (str (fs/path root ".kimun"))]
    (testing "no pointer yet: head, no commit, not behind"
      (is (= {:head first-sha :behind false} (stores/pointer root sdir))))
    (testing "set to HEAD"
      (is (= {:commit first-sha :head first-sha :behind false}
             (stores/set-pointer! root sdir nil)))
      (is (= first-sha (:commit (stores/pointer root sdir)))))
    (testing "a new commit leaves the pointer behind, and moving it records :previous"
      (spit (str (fs/path root "docs" "a.md")) "# A\n\nChanged.\n")
      (git! root "add" "-A")
      (git! root "commit" "-qm" "second")
      (let [second-sha (git! root "rev-parse" "HEAD")]
        (is (true? (:behind (stores/pointer root sdir))))
        (is (= {:commit second-sha :head second-sha :behind false :previous first-sha}
               (stores/set-pointer! root sdir "HEAD")))))))

(deftest changed-data-needs-a-pointer-or-since-and-lists-anchors
  (let [[root first-sha] (repo!)
        sdir (str (fs/path root ".kimun"))]
    (spit (str (fs/path root "docs" "a.md")) "# A\n\nChanged.\n")
    (git! root "add" "-A")
    (git! root "commit" "-qm" "second")
    (testing "no pointer and no --since is a usage error"
      (is (= :cli/usage (err-type #(stores/changed-data sdk root sdir nil)))))
    (testing "with --since, the changed path comes with its anchors"
      (let [d (stores/changed-data sdk root sdir first-sha)
            row (first (filter #(= "docs/a.md" (:path %)) (:files d)))]
        (is (= first-sha (:since d)))
        (is (some? row))
        (is (seq (:anchors row)) "the changed file comes with its anchored row")))
    (testing "safe-git-changed answers nil outside a git repo and a map inside"
      (is (nil? (stores/safe-git-changed sdk (str (ktu/temp-dir "kimun-nogit-")) sdir)))
      (is (map? (stores/safe-git-changed sdk root sdir))))))

(deftest write-project-file-stays-inside-the-project
  (let [root (str (ktu/temp-dir "kimun-write-"))]
    (is (= "docs/out.md" (stores/write-project-file! root "docs/out.md" "# Out\n")))
    (is (= "# Out\n" (slurp (str (fs/path root "docs" "out.md")))))
    (is (= :path/forbidden (err-type #(stores/write-project-file! root "../x.md" "x"))))
    (is (= :path/forbidden (err-type #(stores/write-project-file! root "/tmp/x.md" "x"))))
    (is (= :path/forbidden (err-type #(stores/write-project-file! root ".git/x" "x"))))
    (fs/create-dirs (fs/path root "docs" "dir"))
    (is (= :path/not-a-file (err-type #(stores/write-project-file! root "docs/dir" "x"))))))

(deftest eval-ro-evaluates-in-a-read-only-session
  (let [root (str (ktu/temp-dir "kimun-evalro-"))]
    (is (= [3] (stores/eval-ro sdk root '(+ 1 2))))))
