(ns kimun.command.include-commands-test
  "Direct tests of the `kimun include` command namespace (`kimun.face.cli.commands.include`):
   what its handlers answer on a throwaway git repo, without going through `main/run`."
  (:require [babashka.fs :as fs]
            [babashka.process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.commands.include :as cmd]
            [kimun.test-util.interface :as ktu]))

(def ^:private include-text
  (str "{:include/version 1\n"
       " :store {:path \".kimun\" :git :ignore}\n"
       " :models []\n"
       " :documents [{:glob \"docs/**/*.md\" :model \"TestDoc\"}]\n"
       " :exclude [\"docs/skip.md\"]}\n"))

(defn- git!
  [dir & args]
  (let [r (apply babashka.process/shell {:out :string :err :string :continue true :dir (str dir)} "git" args)]
    (when-not (zero? (:exit r))
      (throw (ex-info (str "git " (str/join " " args) " failed: " (:err r)) {})))
    r))

(defn- write! [dir rel text]
  (let [f (fs/path dir rel)]
    (some-> (fs/parent f) fs/create-dirs)
    (spit (str f) text)))

(defn- repo!
  []
  (let [dir (ktu/temp-dir "kimun-inc-cmd-")]
    (git! dir "init" "-q")
    (git! dir "config" "user.email" "tester@example.com")
    (git! dir "config" "user.name" "tester")
    (write! dir "kimun.include.edn" include-text)
    (write! dir "docs/a.md" "# A\n")
    (git! dir "add" "-A")
    (git! dir "commit" "-qm" "init")
    dir))

(defn- ctx [dir] {:cwd dir :env {}})

(defn- err-of
  "The error type a handler raises (usage errors are raised, not answered as envelopes:
   the face turns them into one)."
  [f]
  (try (f) nil (catch Exception e (:type (ex-data e)))))

(deftest check-answers-ok-and-drift
  (let [dir (repo!)]
    (testing "a declared, tracked document is ok"
      (let [e (cmd/check [] {} (ctx dir))]
        (is (true? (:ok e)))
        (is (= "include check" (:command e)))
        (is (true? (get-in e [:data :ok])))
        (is (false? (get-in e [:data :staged?])))
        (is (= 0 (get-in e [:data :findings :tracked-undeclared])))))
    (testing "an untracked document under the declaration is drift, exit 3"
      (write! dir "docs/b.md" "# B\n")
      (let [e (cmd/check [] {} (ctx dir))]
        (is (false? (:ok e)))
        (is (= "include/drift" (get-in e [:error :type])))
        (is (= 3 (:exit e)))
        (is (= 1 (get-in e [:error :data :findings :declared-not-tracked])))
        (is (= ["docs/b.md"] (get-in e [:error :data :paths :declared-not-tracked])))))
    (testing "--staged checks the staged set instead"
      (git! dir "add" "docs/b.md")
      (let [e (cmd/check [] {:staged true} (ctx dir))]
        (is (true? (:ok e)))
        (is (true? (get-in e [:data :staged?])))))
    (testing "positional arguments are a usage error"
      (is (= :cli/usage (err-of #(cmd/check ["extra"] {} (ctx dir))))))))

(deftest gitignore-prints-and-writes-the-managed-block
  (let [dir (repo!)]
    (testing "without --write it only prints the block"
      (let [e (cmd/gitignore [] {} (ctx dir))]
        (is (true? (:ok e)))
        (is (false? (get-in e [:data :written?])))
        (is (= ".gitignore" (get-in e [:data :path])))
        (is (= [".kimun/" ".kimun/cache/" "!docs/**/*.md"] (vec (butlast (rest (get-in e [:data :lines])))))
            "the store is ignored, its cache too, and the managed glob is negated")
        (is (not (fs/exists? (fs/path dir ".gitignore"))))))
    (testing "--write writes it, keeping what was there, and writing twice is the same"
      (write! dir ".gitignore" "node_modules/\n")
      (let [e (cmd/gitignore [] {:write true} (ctx dir))]
        (is (true? (get-in e [:data :written?])))
        (let [first (slurp (str (fs/path dir ".gitignore")))]
          (is (str/starts-with? first "node_modules/\n"))
          (is (str/includes? first "# >>> kimun include (managed) >>>"))
          (cmd/gitignore [] {:write true} (ctx dir))
          (is (= first (slurp (str (fs/path dir ".gitignore"))))))))
    (testing "positional arguments are a usage error"
      (is (= :cli/usage (err-of #(cmd/gitignore ["x"] {} (ctx dir))))))))

(deftest hook-installs-chains-and-uninstalls
  (let [dir (repo!)]
    (testing "exactly one of --install or --uninstall"
      (is (= :cli/usage (err-of #(cmd/hook [] {} (ctx dir)))))
      (is (= :cli/usage (err-of #(cmd/hook [] {:install true :uninstall true} (ctx dir))))))
    (testing "install writes a managed pre-commit hook that is executable"
      (let [e (cmd/hook [] {:install true} (ctx dir))
            hp (fs/path dir ".git/hooks/pre-commit")]
        (is (true? (:ok e)))
        (is (true? (get-in e [:data :installed])))
        (is (fs/regular-file? hp))
        (is (str/includes? (slurp (str hp)) "kimun include hook (managed)"))
        (is (fs/executable? hp))))
    (testing "installing over a foreign hook chains it into a backup, uninstall restores it"
      (let [hp (str (fs/path dir ".git/hooks/pre-commit"))]
        (fs/delete hp)
        (write! dir ".git/hooks/pre-commit" "#!/bin/sh\necho mine\n")
        (fs/set-posix-file-permissions (str (fs/path dir ".git/hooks/pre-commit")) "rwxr-xr-x")
        (cmd/hook [] {:install true} (ctx dir))
        (is (fs/exists? (fs/path dir ".git/hooks/pre-commit.kimun-prev")) "the old hook is kept")
        (let [e (cmd/hook [] {:uninstall true} (ctx dir))]
          (is (true? (:ok e)))
          (is (false? (get-in e [:data :installed])))
          (is (true? (get-in e [:data :restored])))
          (is (str/includes? (slurp hp) "echo mine") "the previous hook is back in place"))))
    (testing "uninstalling when there is no hook says so"
      (let [hp (str (fs/path dir ".git/hooks/pre-commit"))]
        (fs/delete hp)
        (let [e (cmd/hook [] {:uninstall true} (ctx dir))]
          (is (true? (:ok e)))
          (is (false? (get-in e [:data :installed]))))))))

(deftest dispatch-routes-subcommands-and-refuses-unknown-ones
  (let [dir (repo!)]
    (is (true? (:ok (cmd/dispatch "check" [] {} (ctx dir)))))
    (is (true? (:ok (cmd/dispatch "gitignore" [] {} (ctx dir)))))
    (testing "an unknown subcommand names the known ones and exits 6"
      (let [e (cmd/dispatch "nope" [] {} (ctx dir))]
        (is (false? (:ok e)))
        (is (= 6 (:exit e)))
        (is (= ["check" "gitignore" "hook"] (get-in e [:error :data :known])))
        (is (str/includes? (get-in e [:error :message]) "unknown subcommand `include nope`"))))
    (testing "no subcommand says one is missing"
      (let [e (cmd/dispatch nil [] {} (ctx dir))]
        (is (= 6 (:exit e)))
        (is (str/includes? (get-in e [:error :message]) "missing subcommand"))))))
