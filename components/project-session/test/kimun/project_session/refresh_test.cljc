(ns kimun.project-session.refresh-test
  "The SDK `refresh!`: an open session compares the disk with the watermark it keeps
   (also in memory) and re-reads only what was added, edited or deleted — project
   files and the `@name/…` files of the `:sources` folders — answering what changed
   and what was deleted; a changed declaration, lock or include reloads everything."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
            [kimun.git.core :as git-core]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the group that offers `refresh!`."
  (sdk-compose/compose [journal-sdk/group] []))

(def ^:private readers-clj
  (str "(ns test.readers\n"
       "  \"Readers of the test project.\"\n"
       "  {:iri \"urn:kimun:test:readers:\" :how :declared :by \"test\"})\n"
       "\n"
       "(relation titled \"Title of doc A.\" {:kind :datatype})\n"
       "\n"
       "(defn title-of\n"
       "  \"The frontmatter title of `doc`, or its path.\"\n"
       "  [doc]\n"
       "  (or (get-in doc [:front \"title\"]) (:path doc)))\n"
       "\n"
       "(defn read-doc\n"
       "  \"Says the title of a markdown document.\"\n"
       "  [doc]\n"
       "  (titled (at (:path doc)) (title-of doc)))\n"
       "\n"
       "(reading (files \"docs/**/*.md\") read-doc)\n"
       "(reading (files \"@codigo/*.md\") read-doc)\n"))

(defn- write!
  [root rel text]
  (let [f (fs/path root rel)]
    (fs/create-dirs (fs/parent f))
    (spit (str f) text)))

(defn- make-project
  "A temp project with one reader over `docs/**/*.md` and over the `@codigo/…` files of
   a `:sources` folder outside the root. Returns `[root ext]`."
  []
  (let [root (str (ktu/temp-dir "kimun-refresh-proj-"))
        ext (str (ktu/temp-dir "kimun-refresh-ext-"))]
    (write! root "kimun/readers.clj" readers-clj)
    (write! root "kimun.include.edn"
            (pr-str {:include/version 1 :models [] :documents []
                     :sources {"codigo" ext}}))
    (write! root "docs/a.md" "---\ntitle: Alpha\n---\n\n# Alpha\n")
    (write! ext "x.md" "---\ntitle: Xeno\n---\n\n# Xeno\n")
    [root ext]))

(defn- facts
  "The propositions of `session` as a set of `[r a b how by]`, order aside."
  [session]
  (into #{} (map (juxt :r :a :b :how :by)) (:propositions (:db (session/snapshot session)))))

(defn- refresh
  "Evaluates `(refresh!)` in `session` and returns its answer."
  [session]
  (:value (session/eval! session "(refresh!)")))

(defn- fresh-facts
  "The facts of a freshly opened in-memory session of `root`."
  [root]
  (let [info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try (facts s)
         (finally (session/close! s)))))

(defn- err-type
  [f]
  (try (f) nil
       (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest refresh-re-reads-only-what-changed-on-disk
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
          s (:session info)
          doc (fn [t] (str "---\ntitle: " t "\n---\n\n# " t "\n"))
          x (str (fs/path ext "x.md"))]
      (try
        (testing "with no changes it reads nothing and says so"
          (let [r (refresh s)]
            (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
            (is (not (contains? r :work)) "no incremental sync ran")
            (is (= (fresh-facts root) (facts s)))))
        (testing "an edit of the same size is seen (content, not stat, is compared)"
          ;; same length as the file above, other content
          (spit (str (fs/path root "docs" "a.md")) "---\ntitle: Betas\n---\n\n# Betas\n")
          (let [r (refresh s)]
            (is (= ["docs/a.md"] (:changed r)))
            (is (= [] (:deleted r)))
            (is (not (:reloaded? r))))
          (is (= (fresh-facts root) (facts s)))
          (is (some #(str/includes? (str (nth % 2)) "Betas") (facts s))))
        (testing "an added file is read"
          (write! root "docs/b.md" (doc "Gamma"))
          (let [r (refresh s)]
            (is (= ["docs/b.md"] (:changed r))))
          (is (= (fresh-facts root) (facts s))))
        (testing "a deleted file is retracted for real, and the mark forgets it"
          (fs/delete (str (fs/path root "docs" "a.md")))
          (let [r (refresh s)]
            (is (= [] (:changed r)))
            (is (= ["docs/a.md"] (:deleted r))))
          (is (= (fresh-facts root) (facts s)))
          (is (not (some #(str/includes? (str (nth % 1)) "docs/a.md") (facts s))))
          (testing "a later refresh with no changes says so again"
            (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))))
        (testing "the :sources folder is watched under its @name"
          (spit x (doc "Yago"))
          (is (= ["@codigo/x.md"] (:changed (refresh s))))
          (is (= (fresh-facts root) (facts s)))
          (write! ext "y.md" (doc "Zeta"))
          (is (= ["@codigo/y.md"] (:changed (refresh s))))
          (is (= (fresh-facts root) (facts s)))
          (fs/delete x)
          (is (= ["@codigo/x.md"] (:deleted (refresh s))))
          (is (= (fresh-facts root) (facts s)))
          (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted]))))
        (finally
          (session/close! s)
          (fs/delete-tree root)
          (fs/delete-tree ext)))))

(deftest refresh-reloads-everything-when-a-declaration-changes
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (testing "editing a declaration answers :reloaded? and matches a fresh session"
        (spit (str (fs/path root "kimun" "readers.clj"))
              (str/replace readers-clj "Title of doc A." "Title of document A."))
        (let [r (refresh s)]
          (is (= {:changed [] :deleted [] :reloaded? true} r) "no file is said to change when only a declaration did")
          (is (= (fresh-facts root) (facts s)))))
      (testing "editing kimun.include.edn reloads everything too"
        (write! root "kimun.include.edn"
                (pr-str {:include/version 1 :models [] :documents []
                         :sources {"codigo" ext "otro" ext}}))
        (let [r (refresh s)]
          (is (true? (:reloaded? r)))
          (is (= (fresh-facts root) (facts s)))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-keeps-what-the-session-transacted-in-memory
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (session/transact! s [{:op :assert :r "test.readers/titled" :a "mem" :b "Only in session"}])
      (is (some #(and (= "mem" (nth % 1)) (= "Only in session" (nth % 2))) (facts s)))
      (spit (str (fs/path root "docs" "a.md")) (str "---\ntitle: Alpha\n---\n\n# Alpha edited\n"))
      (let [r (refresh s)]
        (is (= ["docs/a.md"] (:changed r)))
        (is (not (:reloaded? r))))
      (testing "the in-memory proposition survives the incremental refresh"
        (is (some #(and (= "mem" (nth % 1)) (= "Only in session" (nth % 2))) (facts s))))
      (testing "a full reload drops it, as today"
        (:value (session/eval! s "(reload!)"))
        (is (not (some #(= "mem" (nth % 1)) (facts s)))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest a-deleted-path-alone-is-retracted-without-reloading-everything
  (let [[root ext] (make-project)
        ctx (atom nil)
        info (project-session/open-project-session root {:sdk (fn [c] (reset! ctx c) (test-sdk c)) :memory true})
        s (:session info)]
    (try
      (session/transact! s [{:op :assert :r "test.readers/titled" :a 'mem :b "Only in session"}])
      (fs/delete (str (fs/path root "docs" "a.md")))
      ((:reload-fn @ctx) ["docs/a.md"])
      (is (not (some #(str/includes? (str (nth % 1)) "docs/a.md") (facts s))))
      (is (some #(= "Only in session" (nth % 2)) (facts s)) "a full reload would have dropped it")
      (is (= {:changed [] :deleted []} (refresh s)) "the mark forgot it too")
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-respects-read-only-mode-like-reload
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true :read-only true})
        s (:session info)]
    (try
      (is (= :eval/read-only (err-type #(:value (session/eval! s "(refresh!)")))))
      (is (= :eval/read-only (err-type #(:value (session/eval! s "(reload!)")))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-works-over-the-database-backend-too
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :engine :database})
        s (:session info)]
    (try
      (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))
      (spit (str (fs/path root "docs" "a.md")) "---\ntitle: Delta\n---\n\n# Delta\n")
      (is (= ["docs/a.md"] (:changed (refresh s))))
      (is (= (fresh-facts root) (facts s)))
      (fs/delete (str (fs/path ext "x.md")))
      (is (= ["@codigo/x.md"] (:deleted (refresh s))))
      (is (= (fresh-facts root) (facts s)))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(defn- git!
  "Runs `git args` in `root`; fails the test when git fails."
  [root & args]
  (let [p (-> (ProcessBuilder. ^java.util.List (into ["git" "-c" "user.name=t" "-c" "user.email=t@e"] args))
              (.directory (java.io.File. root))
              (.redirectErrorStream true)
              .start)
        out (slurp (.getInputStream p))]
    (is (zero? (.waitFor p)) (str "git " (str/join " " args) ": " out))))

(defn- git-calls
  "Runs `(f)` counting every git process it launches (`kimun.git.core/run`); returns
   `[result count]`."
  [f]
  (let [n (atom 0)
        orig @#'git-core/run]
    (with-redefs [git-core/run (fn [& a] (swap! n inc) (apply orig a))]
      [(f) @n])))

(defn- git-project
  "A temp project inside a git repository with everything committed, `docs/ignored.md`
   ignored by `.gitignore`. Returns `[root ext]`."
  []
  (let [[root ext] (make-project)]
    (write! root ".gitignore" "ignored.md\n")
    (write! root "docs/ignored.md" "ignored\n")
    (git! root "init" "-q")
    (git! root "add" ".")
    (git! root "commit" "-qm" "init")
    [root ext]))

(deftest refresh-without-changes-launches-no-git-process
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (let [[r n] (git-calls #(refresh s))]
        (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
        (is (zero? n) "a refresh! without changes runs no git process"))
      (let [[r n] (git-calls #(refresh s))]
        (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
        (is (zero? n) "nor does the next one"))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-of-a-git-ignored-edit-answers-no-changes-and-stays-fast
  (let [[root ext] (git-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)
        f (str (fs/path root "docs" "ignored.md"))]
    (try
      (let [[r n] (git-calls #(refresh s))]
        (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
        (is (zero? n) "fast after opening"))
      (testing "an edit of the ignored file changes nothing: it is not in the signature, no git at all"
        (spit f "changed\n")
        (let [[r n] (git-calls #(refresh s))]
          (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])) "git ignores the file")
          (is (zero? n) "the ignored file is not watched: not even the slow path ran")))
      (testing "and it stays fast"
        (let [[r n] (git-calls #(refresh s))]
          (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
          (is (zero? n))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-sees-a-changed-ignore-rule
  (let [[root ext] (git-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))
      (testing "the rule stops ignoring docs/ignored.md: the file is seen"
        (spit (str (fs/path root ".gitignore")) "\n")
        (let [r (refresh s)]
          (is (contains? (set (:changed r)) "docs/ignored.md")
              ".gitignore changed too, and the file it stopped ignoring is seen"))
        (is (= (fresh-facts root) (facts s))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest a-commit-that-touches-no-file-gives-no-changes
  (let [[root ext] (git-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))
      (git! root "commit" "--allow-empty" "-qm" "empty")
      (let [[r n] (git-calls #(refresh s))]
        (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])) "no false changes")
        (is (zero? n) "no file changed on disk: not even the slow path ran"))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-without-changes-is-fast-also-over-a-saved-database
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :engine :database})
        s (:session info)]
    (try
      (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))
      (session/close! s)
      (let [info2 (project-session/open-project-session root {:sdk test-sdk :engine :database})
            s2 (:session info2)]
        (try
          (let [[r n] (git-calls #(refresh s2))]
            (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
            (is (zero? n) "a session reopened from the saved database answers without git"))
          (finally
            (session/close! s2))))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(defn- locked-project
  "A temp git project with one reader over `docs/**/*.md` and a `kimun.lock.edn` that pins
   an external package `ext/view` living in `pkg`, outside the root. Returns `[root pkg]`."
  []
  (let [root (str (ktu/temp-dir "kimun-refresh-lock-"))
        pkg (str (ktu/temp-dir "kimun-refresh-lockpkg-"))
        entry "(ns ext.view \"External package.\" {:iri \"urn:ext:view:\" :how :declared :by \"ext\"})\n(relation seen \"A was seen as B.\")\n"
        sha (apply str (repeat 64 "a"))]
    (write! root "kimun/readers.clj" readers-clj)
    (write! root "kimun.include.edn" (pr-str {:include/version 1 :models [] :documents []}))
    (write! root "docs/a.md" "---\ntitle: Alpha\n---\n\n# Alpha\n")
    (write! pkg "pkg.edn" (pr-str {:id 'ext/view :ring 1 :version "0.1.0" :entry "src/view.clj"
                                   :sha256 sha :requires {} :provides {:ontologies []}}))
    (write! pkg "src/view.clj" entry)
    (write! root "kimun.lock.edn" (pr-str [{:id 'ext/view :path pkg :sha256 sha}]))
    (git! root "init" "-q")
    (git! root "add" ".")
    (git! root "commit" "-qm" "init")
    [root pkg entry]))

(deftest refresh-watches-a-locked-package-outside-the-root
  (let [[root pkg entry] (locked-project)
        entry-f (str (fs/path pkg "src" "view.clj"))
        pkg-f (str (fs/path pkg "pkg.edn"))
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (let [[r n] (git-calls #(refresh s))]
        (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
        (is (zero? n)))
      (testing "editing the .clj entry of the package outside the root reloads"
        (spit entry-f (str entry "; editado\n"))
        (let [[r n] (git-calls #(refresh s))]
          (is (true? (:reloaded? r)) "the locked entry is a declaration: the session reloads")
          (is (pos? n) "the slow path ran: the signature saw the outside file"))
        (is (= (fresh-facts root) (facts s))))
      (testing "editing its pkg.edn is seen too"
        (spit pkg-f (pr-str {:id 'ext/view :ring 1 :version "0.2.0" :entry "src/view.clj"
                             :sha256 (apply str (repeat 64 "a")) :requires {} :provides {:ontologies []}}))
        (let [[r n] (git-calls #(refresh s))]
          (is (pos? n) "the signature contains the outside pkg.edn: the slow path ran")
          (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree pkg)))))

(deftest refresh-stays-fast-when-only-ignored-files-change
  (let [[root ext] (make-project)
        _ (write! root ".gitignore" "runs/\ngen/\n")
        _ (write! root "runs/records/a.edn" "a\n")
        _ (write! root "gen/g.md" "---\ntitle: G\n---\n")
        _ (write! root "kimun.include.edn"
                  (pr-str {:include/version 1 :models [] :documents []
                           :generated ["gen/**"] :sources {"codigo" ext}}))
        _ (git! root "init" "-q")
        _ (git! root "add" ".")
        _ (git! root "commit" "-qm" "init")
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (let [[r n] (git-calls #(refresh s))]
        (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
        (is (zero? n)))
      (testing "a new file and an edit in the ignored folder, five times: no changes, no git"
        (dotimes [i 5]
          (write! root (str "runs/records/n" i ".edn") (str i "\n"))
          (spit (str (fs/path root "runs" "records" "a.edn")) (str "edit " i "\n"))
          (let [[r n] (git-calls #(refresh s))]
            (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted]))
                (str "write " i ": git ignores the folder"))
            (is (zero? n) (str "write " i ": not even the slow path ran")))))
      (testing "an ignored file marked :generated that changes is seen"
        (spit (str (fs/path root "gen" "g.md")) "---\ntitle: G2\n---\n")
        (let [r (refresh s)]
          (is (contains? (set (:changed r)) "gen/g.md")))
        (is (= (fresh-facts root) (facts s))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest a-new-ignored-file-in-a-non-closed-folder-takes-the-slow-path-once
  (let [[root ext] (make-project)
        _ (write! root ".gitignore" "tmp/*\n")
        _ (write! root "tmp/x.txt" "x\n")
        _ (git! root "init" "-q")
        _ (git! root "add" ".")
        _ (git! root "commit" "-qm" "init")
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))
      (testing "tmp/ is ignored only in its contents: a new file there asks git once"
        (write! root "tmp/y.txt" "y\n")
        (let [[r n] (git-calls #(refresh s))]
          (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])) "git ignores it")
          (is (pos? n) "the slow path ran once"))
        (let [[r n] (git-calls #(refresh s))]
          (is (= {:changed [] :deleted []} (select-keys r [:changed :deleted])))
          (is (zero? n) "and the new signature was kept: fast again")))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest a-change-of-the-ignore-rule-of-a-closed-folder-is-seen
  (let [[root ext] (make-project)
        _ (write! root ".gitignore" "")
        _ (write! root "cache/.gitignore" "*\n")
        _ (write! root "cache/data.txt" "d\n")
        _ (git! root "init" "-q")
        _ (git! root "add" ".")
        _ (git! root "commit" "-qm" "init")
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (is (= {:changed [] :deleted []} (select-keys (refresh s) [:changed :deleted])))
      (testing "cache/ closes itself with its own ignore file; emptying it opens it"
        (spit (str (fs/path root "cache" ".gitignore")) "\n")
        (let [r (refresh s)]
          (is (contains? (set (:changed r)) "cache/data.txt")
              "the rule of the closed folder is watched, and the file it hid is seen")))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest refresh-of-one-edited-file-recomputes-only-its-entry
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (testing "an edit of an ordinary file already in the mark skips git's file lists"
        (spit (str (fs/path root "docs" "a.md")) "---\ntitle: Eta\n---\n\n# Eta\n")
        (let [[r n] (git-calls #(refresh s))]
          (is (= ["docs/a.md"] (:changed r)))
          (is (= [] (:deleted r)))
          (is (not (:reloaded? r)))
          (is (<= n 2) (str "only the sync's own git (the new HEAD), not the file lists: " n)))
        (is (= (fresh-facts root) (facts s))))
      (testing "an edit in the :sources folder takes the same shortcut"
        (spit (str (fs/path ext "x.md")) "---\ntitle: Iota\n---\n\n# Iota\n")
        (let [[r n] (git-calls #(refresh s))]
          (is (= ["@codigo/x.md"] (:changed r)))
          (is (<= n 3) (str "only the sync's own git, and one more to compare a file of the same size: " n)))
        (is (= (fresh-facts root) (facts s))))
      (testing "a new file still asks git"
        (write! root "docs/c.md" "---\ntitle: Kappa\n---\n\n# Kappa\n")
        (let [[r n] (git-calls #(refresh s))]
          (is (= ["docs/c.md"] (:changed r)))
          (is (pos? n) "a new file needs git's file list")))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest a-touched-file-with-the-same-content-did-not-change
  (let [[root ext] (make-project)
        session (:session (project-session/open-project-session root {:sdk test-sdk :memory true}))
        same! (fn [f] (spit (str f) (slurp (str f))))]
    (try
      (is (= {:changed [] :deleted []} (refresh session)))
      (Thread/sleep 20)
      (same! (fs/path root "docs/a.md"))
      (same! (fs/path ext "x.md"))
      (is (= {:changed [] :deleted []} (refresh session)) "written again with the same text")
      (write! root "docs/a.md" "---\ntitle: Beta\n---\n\n# Beta\n")
      (is (= {:changed ["docs/a.md"] :deleted []} (refresh session)) "a real edit is still seen")
      (finally
        (session/close! session)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))
