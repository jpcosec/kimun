(ns kimun.seen.core-test
  "Direct tests of `kimun.seen.core` on a throwaway git repo: where the pointer lives, reading and
   moving it, what git says changed since it, a read-only evaluation over the project, and the
   confined write of a project file."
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

(defn- err-of [f] (try (f) nil (catch Exception e (:type (ex-data e)))))

(deftest the-pointer-directory-comes-from-opts-env-or-the-root
  (is (= "/tmp/x" (stores/seen-dir "/tmp/x" {:store "/tmp/x"} {})) "`--store` is the directory itself")
  (is (= "/tmp/y" (stores/seen-dir "/tmp/x" {} {"KIMUN_STORE" "/tmp/y"})) "`$KIMUN_STORE` too")
  (is (= "/tmp/x/.kimun" (stores/seen-dir "/tmp/x" {} {})) "otherwise `<root>/.kimun`"))

(deftest the-pointer-reads-and-moves-against-git-head
  (let [[dir sha] (repo! (ktu/temp-dir "kimun-ops-stores-"))
        sdir (stores/seen-dir dir {} {})]
    (testing "no pointer yet: head only, nothing behind"
      (is (= {:head sha :behind false} (stores/pointer dir sdir))))
    (testing "set-pointer! without a target pins HEAD and reports what was there"
      (is (= {:commit sha :head sha :behind false} (stores/set-pointer! dir sdir nil)))
      (is (= {:commit sha :head sha :behind false} (stores/pointer dir sdir))))
    (testing "a new commit leaves the pointer behind, and moving it catches up"
      (write! dir "docs/b.md" "# B\n")
      (git! dir "add" "-A")
      (git! dir "commit" "-qm" "second")
      (let [sha2 (git! dir "rev-parse" "HEAD")]
        (is (= {:commit sha :head sha2 :behind true} (stores/pointer dir sdir)))
        (is (= {:commit sha2 :head sha2 :behind false :previous sha} (stores/set-pointer! dir sdir nil)))
        (is (= {:head sha2 :behind false :commit sha2} (stores/pointer dir sdir)))
        (testing "moving it back is behind again"
          (is (= {:commit sha :head sha2 :behind true :previous sha2} (stores/set-pointer! dir sdir sha))))))))

(deftest what-git-says-changed-since-the-pointer
  (let [[dir sha] (repo! (ktu/temp-dir "kimun-ops-changed-"))
        sdir (stores/seen-dir dir {} {})]
    (is (= :cli/usage (err-of #(stores/changed-data sdk dir sdir nil))) "no pointer and no --since is usage")
    (stores/set-pointer! dir sdir nil)
    (write! dir "kimun/app.clj" "(ns app)\n(relation depends-on \"A depends on B.\")\n(depends-on svc.web svc.db)\n")
    (git! dir "add" "-A")
    (git! dir "commit" "-qm" "change")
    (let [{:keys [since head files]} (stores/changed-data sdk dir sdir nil)]
      (is (= sha since) "default reference is the pointer")
      (is (not= sha head))
      (is (some #(= "kimun/app.clj" (:path %)) files))
      (is (vector? (:anchors (first files))) "each changed file carries the anchors of its path"))
    (testing "`--since` wins over the pointer"
      (is (= (:head (stores/pointer dir sdir)) (:since (stores/changed-data sdk dir sdir "HEAD")))))))

(deftest safe-git-changed-is-nil-outside-git
  (let [plain (ktu/temp-dir "kimun-ops-plain-")]
    (is (nil? (stores/safe-git-changed sdk plain (stores/seen-dir plain {} {})))))
  (let [[dir _] (repo! (ktu/temp-dir "kimun-ops-safe-"))]
    (is (map? (stores/safe-git-changed sdk dir (stores/seen-dir dir {} {}))))))

(deftest eval-ro-reads-the-project-and-writes-nothing
  (let [[dir _] (repo! (ktu/temp-dir "kimun-ops-evalro-"))]
    (is (= [3] (stores/eval-ro sdk dir '(+ 1 2))))
    (is (= {:term "svc.api"} (-> (stores/eval-ro sdk dir '(about "svc.web")) first :results first :other))
        "the project's declarations are what the evaluation reads")
    (is (not (fs/exists? (fs/path dir ".kimun"))) "no pointer is created by reading")))

(deftest write-project-file-stays-inside-the-project
  (let [dir (ktu/temp-dir "kimun-ops-write-")]
    (is (= "docs/out/n.md" (stores/write-project-file! dir "docs/out/n.md" "# N\n")))
    (is (= "# N\n" (slurp (str (fs/path dir "docs/out/n.md")))) "creates the directories it needs")
    (is (= :path/forbidden (err-of #(stores/write-project-file! dir "../escape.md" "x"))))
    (is (= :path/forbidden (err-of #(stores/write-project-file! dir "/etc/passwd" "x"))))
    (is (= :path/forbidden (err-of #(stores/write-project-file! dir ".kimun/seen.edn" "x"))))
    (is (= :path/forbidden (err-of #(stores/write-project-file! dir ".git/x" "x"))))
    (is (= :path/not-a-file (err-of #(stores/write-project-file! dir "docs" "x")))
        "a directory is reported as such, not as an unexpected failure")))
