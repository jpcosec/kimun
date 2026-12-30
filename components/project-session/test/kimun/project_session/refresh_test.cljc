(ns kimun.project-session.refresh-test
  "The SDK `refresh!`: an open session compares the disk with the watermark it keeps
   (also in memory) and re-reads only what was added, edited or deleted — project
   files and the `@name/…` files of the `:sources` folders — answering what changed
   and what was deleted; a changed declaration, lock or include reloads everything."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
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
