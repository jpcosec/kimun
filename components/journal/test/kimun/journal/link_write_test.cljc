(ns kimun.journal.link-write-test
  "Writing through symbolic links: a refused write leaves the tree as it was and
   copies nothing from `.git`; an allowed one changes the target and the link
   stays a link, also on revert."
  (:require [babashka.fs :as fs]
            [babashka.process :as process]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.journal.core :as activity]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.project-files.interface.sdk :as project-files-sdk]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(def ^:private secret "s3cr3t-of-the-remote-url")

(defn- git! [dir & args]
  (:out (apply process/shell {:out :string :err :string :dir (str dir)} "git" args)))

(defn- link! [root path to]
  (fs/create-sym-link (fs/path root path) to))

(defn- project []
  (let [root (str (fs/real-path (ktu/temp-dir "kimun-links-")))
        out (str (fs/real-path (ktu/temp-dir "kimun-links-out-")))]
    (git! root "init" "-q")
    (git! root "remote" "add" "origin" (str "https://user:" secret "@example.invalid/x.git"))
    (spit (str root "/.gitignore") ".kimun/\n")
    (fs/create-dirs (str root "/.kimun"))
    (spit (str root "/.kimun/private.md") secret)
    (spit (str out "/out.md") "outside\n")
    (fs/create-dirs (str root "/docs"))
    (spit (str root "/docs/real.md") "real\n")
    (link! root "git_link" ".git")
    (link! root "chain.md" "git_link/config")
    (link! root "direct.md" ".git/config")
    (link! root "kimun.md" ".kimun/private.md")
    (link! root "out.md" (str out "/out.md"))
    (link! root "outdir" out)
    (link! root "hop.md" "chain.md")
    (link! root "dangling-git.md" ".git/new-file")
    (link! root "dangling-out.md" (str out "/new.md"))
    (link! root "loop.md" "loop.md")
    (link! root "inner.md" "docs/real.md")
    (link! root "inner-chain.md" "inner.md")
    (link! root "docdir" "docs")
    (link! root "later.md" "docs/later.md")
    (git! root "add" "-A")
    (git! root "-c" "user.name=t" "-c" "user.email=t@t" "commit" "-qm" "init")
    {:root root :out out}))

(def ^:private forbidden
  ["git_link/config" "chain.md" "direct.md" "kimun.md" "out.md" "outdir/out.md" "hop.md"
   "dangling-git.md" "dangling-out.md" "loop.md"])

(defn- tree
  "Every entry of `dir` but the git dir and `.kimun`: its link or its content."
  [dir]
  (into (sorted-map)
        (for [f (fs/glob dir "**" {:hidden true})
              :let [rel (str (fs/relativize dir f))]
              :when (not (re-find #"^\.(git|kimun)(/|$)" rel))]
          [rel (cond (fs/sym-link? f) [:link (str (fs/read-link f))]
                     (fs/directory? f) :dir
                     :else (slurp (str f)))])))

(defn- leaks
  "Where `secret` shows up in what kimun keeps: its refs, pending writes and `.kimun`."
  [root]
  (concat
   (for [ref (str/split-lines (git! root "for-each-ref" "--format=%(refname)" "refs/kimun"))
         :when (seq ref)
         commit (str/split-lines (git! root "rev-list" ref))
         line (str/split-lines (git! root "ls-tree" "-r" commit))
         :let [sha (second (re-find #"blob (\S+)" line))]
         :when (and sha (str/includes? (git! root "cat-file" "blob" sha) secret))]
     [ref line])
   (for [d [".git/kimun-pending" ".kimun"]
         f (fs/glob (str root "/" d) "**" {:hidden true})
         :when (and (fs/regular-file? f)
                    (not= "private.md" (fs/file-name f))
                    (str/includes? (slurp (str f)) secret))]
     (str f))))

(defn- raised [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest a-refused-write-leaves-the-tree-as-it-was
  (let [{:keys [root out]} (project)
        before (tree root)
        outside (tree out)]
    (doseq [path forbidden]
      (testing path
        (is (= :path/forbidden
               (raised #(activity/record-write! root [{:path path :content "X"}] {}))))
        (testing "with another file in the same write"
          (is (= :path/forbidden
                 (raised #(activity/record-write! root [{:path "docs/real.md" :content "X"}
                                                        {:path path :content "X"}]
                                                  {})))))
        (testing "with a write of the caller's own"
          (is (some? (raised #(activity/record-write!
                               root [{:path path}] {:write-fn (fn [_] (throw (ex-info "no" {:type :x})))})))))))
    (is (= before (tree root)))
    (is (= outside (tree out)))
    (is (= "" (git! root "status" "--porcelain")))
    (is (empty? (leaks root)))
    (is (empty? (activity/read-activities root)))))

(deftest a-refused-sdk-write-leaves-the-tree-as-it-was
  (let [{:keys [root]} (project)
        before (tree root)
        sdk (sdk-compose/compose [project-writer-sdk/group project-files-sdk/group journal-sdk/group] [])
        {:keys [session]} (project-session/open-project-session root {:sdk sdk :memory true})]
    (try
      (doseq [path forbidden
              form [(format "(write-file! %s \"X\")" (pr-str path))
                    (format "(save-blocks! %s [{:content \"X\"}])" (pr-str path))
                    (format "(save-many! [{:path \"docs/real.md\" :content \"X\"} {:path %s :content \"X\"}])"
                            (pr-str path))]]
        (testing form
          (is (some? (raised #(:value (session/eval! session form)))))
          (is (= before (tree root)))))
      (is (= "" (git! root "status" "--porcelain")))
      (is (empty? (leaks root)))
      (testing "an allowed write through a link changes its target"
        (session/eval! session "(write-file! \"inner-chain.md\" \"new\\n\")")
        (is (= "new\n" (slurp (str root "/docs/real.md"))))
        (session/eval! session "(save-many! [{:path \"docdir/real.md\" :content \"again\\n\"}])")
        (is (= "again\n" (slurp (str root "/docs/real.md"))))
        (is (= (dissoc before "docs/real.md" "inner.md" "inner-chain.md" "docdir" "docdir/real.md")
               (dissoc (tree root) "docs/real.md" "inner.md" "inner-chain.md" "docdir" "docdir/real.md")))
        (is (fs/sym-link? (str root "/inner-chain.md")))
        (is (fs/sym-link? (str root "/inner.md"))))
      (finally (session/close! session)))))

(deftest writing-and-reverting-through-a-link-keeps-the-link
  (let [{:keys [root]} (project)
        before (tree root)
        act (:activity (activity/record-write! root [{:path "inner-chain.md" :content "new\n"}
                                                     {:path "later.md" :content "made\n"}]
                                               {}))]
    (is (= ["docs/real.md" "docs/later.md"] (mapv :path (:entries act))))
    (is (= "new\n" (slurp (str root "/inner.md"))))
    (is (= "made\n" (slurp (str root "/later.md"))))
    (is (fs/sym-link? (str root "/inner-chain.md")))
    (is (fs/sym-link? (str root "/later.md")))
    (activity/revert! root (:id act) {})
    (is (= before (tree root)))))

(deftest deleting-a-link-removes-the-link-and-revert-puts-it-back
  (let [{:keys [root out]} (project)
        before (tree root)
        outside (tree out)]
    (doseq [path ["inner.md" "direct.md" "out.md" "dangling-git.md" "docdir" "loop.md"]]
      (testing path
        (let [act (:activity (activity/delete-file! root path {}))]
          (is (= [path] (mapv :path (:entries act))))
          (is (not (fs/sym-link? (str root "/" path))))
          (is (= "real\n" (slurp (str root "/docs/real.md"))))
          (activity/revert! root (:id act) {})
          (is (= before (tree root))))))
    (is (= outside (tree out)))
    (is (empty? (leaks root)))))

(deftest a-declared-external-root-is-written-through-a-link
  (let [{:keys [root out]} (project)
        opts {:external-roots [out]}
        act (:activity (activity/record-write! root [{:path "outdir/out.md" :content "new\n"}] opts))]
    (is (= (str out "/out.md") (:path (first (:entries act)))))
    (is (= "new\n" (slurp (str out "/out.md"))))
    (activity/revert! root (:id act) opts)
    (is (= "outside\n" (slurp (str out "/out.md"))))
    (is (fs/sym-link? (str root "/outdir")))
    (testing "but not into its git dir"
      (fs/create-dirs (str out "/.git"))
      (spit (str out "/.git/config") secret)
      (link! root "their-config.md" (str out "/.git/config"))
      (is (= :path/forbidden
             (raised #(activity/record-write! root [{:path "their-config.md" :content "X"}] opts))))
      (is (= secret (slurp (str out "/.git/config")))))))

(deftest a-refused-write-only-undoes-what-it-changed
  (let [{:keys [root]} (project)
        before (tree root)]
    (is (= :x (raised #(activity/record-write!
                        root [{:path "inner.md"} {:path "docs/other.md"}]
                        {:write-fn (fn [_]
                                     (spit (str root "/docs/real.md") "half\n")
                                     (throw (ex-info "no" {:type :x})))}))))
    (is (= before (tree root)))))
