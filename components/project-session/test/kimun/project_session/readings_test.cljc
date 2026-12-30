(ns kimun.project-session.readings-test
  "The SDK `readings`: what the session says of each `(reading …)` — the files its pattern
   matched, the ones its reader read, and the ones it failed on with the motive — without
   reading any document again, also after `refresh!` and when reopened from the saved
   database, `:sources` folders included."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.project-session.interface :as project-session]
            [kimun.journal.interface.sdk :as journal-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.source-reading.interface.sdk :as source-reading-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: `readings` and `refresh!`."
  (sdk-compose/compose [source-reading-sdk/group journal-sdk/group] []))

(def ^:private readers-clj
  (str "(ns test.readers\n"
       "  \"Readers of the test project.\"\n"
       "  {:iri \"urn:kimun:test:readers:\" :how :declared :by \"test\"})\n"
       "\n"
       "(relation titled \"Title.\" {:kind :datatype})\n"
       "\n"
       "(defn read-doc\n"
       "  \"Says the path of `doc`; a doc titled Beta fails (a text where a term goes).\"\n"
       "  [doc]\n"
       "  (when (= \"Beta\" (get-in doc [:front \"title\"]))\n"
       "    (throw (ex-info \"a text where a term goes\" {:line 7})))\n"
       "  (titled (at (:path doc)) (:path doc)))\n"
       "\n"
       "(reading (files \"docs/*.md\") read-doc)\n"
       "(reading (files \"empty/*.md\") read-doc)\n"
       "(reading (files \"@codigo/*.md\") read-doc)\n"))

(defn- write!
  [root rel text]
  (let [f (fs/path root rel)]
    (fs/create-dirs (fs/parent f))
    (spit (str f) text)))

(defn- make-project
  "A temp project whose readers reach `docs/*.md`, `empty/*.md` (nothing there) and the
   `@codigo/…` files of a `:sources` folder outside the root. `docs/b.md` fails its
   reader. Returns `[root ext]`."
  []
  (let [root (str (ktu/temp-dir "kimun-readings-proj-"))
        ext (str (ktu/temp-dir "kimun-readings-ext-"))
        doc (fn [t boom?] (str "---\ntitle: " t "\n---\n\n# " t "\n" (when boom? "boom\n")))]
    (write! root "kimun/readers.clj" readers-clj)
    (write! root "kimun.include.edn"
            (pr-str {:include/version 1 :models [] :documents []
                     :sources {"codigo" ext}}))
    (write! root "docs/a.md" (doc "Alpha" false))
    (write! root "docs/b.md" (doc "Beta" true))
    (write! root "docs/c.md" (doc "Gamma" false))
    (write! ext "x.md" (doc "Xeno" false))
    [root ext]))

(defn- readings
  "Evaluates `(readings …)` in `session` and returns its answer."
  ([session] (:value (session/eval! session "(readings)")))
  ([session form] (:value (session/eval! session form))))

(defn- by-pattern
  "The `:readings` rows of `answer` as `{pattern row}`."
  [answer]
  (into {} (map (juxt :pattern identity)) (:readings answer)))

(deftest a-reading-that-fails-on-one-of-three-files-says-the-three-and-the-motive
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (let [answer (readings s)
            rows (by-pattern answer)
            docs (:readings answer)]
        (is (= true (:known? answer)))
        (is (= 3 (count docs)) "every reading is listed, the one that matches nothing with 0")
        (testing "the failing reading says the three it matched, the two it read, the failed one"
          (let [r (get rows "docs/*.md")]
            (is (= 3 (:matched r)))
            (is (= 2 (:read r)))
            (is (= 1 (count (:failed r))))
            (is (= "docs/b.md" (get-in r [:failed 0 :path])))
            (is (= :declare/reading (get-in r [:failed 0 :type])))
            (is (str/includes? (get-in r [:failed 0 :message]) "readers.clj:7:")
                "the line of the form that failed is in the message")
            (is (= "kimun/readers.clj" (get-in r [:at :file])) "where it is declared")
            (is (string? (:context r)))
            (is (not (contains? r :matched-files)) "the full list only when asked")))
        (testing "a reading that matched no file comes with 0, not omitted"
          (let [r (get rows "empty/*.md")]
            (is (= 0 (:matched r)))
            (is (= 0 (:read r)))
            (is (= [] (:failed r)))))
        (testing "the :sources folder's files are among the matched"
          (is (= 1 (:matched (get rows "@codigo/*.md"))))
          (is (= 1 (:read (get rows "@codigo/*.md")))))
        (testing "the summary counts the distinct documents"
          (is (= {:readings 3 :documents-matched 4 :documents-read 3 :documents-failed 1}
                 (:summary answer))))
        (testing "with {:files true} the full list of files that matched comes"
          (let [r (get (by-pattern (readings s "(readings {:files true})")) "docs/*.md")]
            (is (= ["docs/a.md" "docs/b.md" "docs/c.md"] (:matched-files r))))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest after-fixing-the-file-and-refresh-the-failure-is-gone
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true})
        s (:session info)]
    (try
      (is (= 1 (count (:failed (get (by-pattern (readings s)) "docs/*.md")))))
      (spit (str (fs/path root "docs" "b.md")) "---\ntitle: Beta-fixed\n---\n\n# Beta fixed\n")
      (let [r (readings s "(refresh!)")]
        (is (= ["docs/b.md"] (:changed r))))
      (let [row (get (by-pattern (readings s)) "docs/*.md")]
        (is (= 3 (:matched row)))
        (is (= 3 (:read row)) "the fixed file is read again")
        (is (= [] (:failed row)) "the failure is gone")
        (is (= [] (:reading-errors (readings s))))
        (is (= {:readings 3 :documents-matched 4 :documents-read 4 :documents-failed 0}
               (:summary (readings s)))))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest a-session-that-read-nothing-says-it-does-not-know
  (let [[root ext] (make-project)
        info (project-session/open-project-session root {:sdk test-sdk :memory true :no-reading true})
        s (:session info)]
    (try
      (let [answer (readings s)]
        (is (= false (:known? answer)))
        (is (string? (:reason answer)) "it says why, it does not invent"))
      (finally
        (session/close! s)
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest reopened-from-the-saved-database-it-answers-the-same
  (let [[root ext] (make-project)]
    (try
      (let [first (project-session/open-project-session root {:sdk test-sdk})
            s (:session first)
            answer (readings s)]
        (is (= :database (project-session/session-backend s)))
        (session/close! s)
        (let [second (project-session/open-project-session root {:sdk test-sdk})
              s2 (:session second)
              again (readings s2)]
          (try
            (is (= :noop (:engine-mode @(:state s2))))
            (is (= (:readings answer) (:readings again))
                "the same readings, without reading any document again")
            (is (= (:reading-errors answer) (:reading-errors again)))
            (is (= (:summary answer) (:summary again)))
            (is (= ["docs/a.md" "docs/b.md" "docs/c.md"]
                   (:matched-files (get (by-pattern (readings s2 "(readings {:files true})")) "docs/*.md"))))
            (finally
              (session/close! s2)))))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree ext)))))

(deftest two-readings-of-the-same-files-keep-their-own-failures
  (let [[root ext] (make-project)]
    (write! root "kimun/readers.clj"
            (str readers-clj
                 "\n(defn read-all \"Reads every doc.\" [doc] (titled (at (:path doc)) \"again\"))\n"
                 "(reading (files \"docs/*.md\") read-all)\n"))
    (let [s (:session (project-session/open-project-session root {:sdk test-sdk :memory true}))]
      (try
        (is (= [[3 2 1] [3 3 0]]
               (->> (:readings (readings s))
                    (filter #(= "docs/*.md" (:pattern %)))
                    (sort-by #(get-in % [:at :line]))
                    (mapv (juxt :matched :read (comp count :failed))))))
        (finally
          (session/close! s)
          (fs/delete-tree root)
          (fs/delete-tree ext))))))

(deftest a-database-saved-without-what-its-readings-reached-reads-them-again
  (let [[root ext] (make-project)]
    (try
      (let [s (:session (project-session/open-project-session root {:sdk test-sdk}))
            answer (readings s)
            file (str (:problems-file (session/remembered s)))]
        (session/close! s)
        ;; as an earlier version, which did not keep them, left it
        (spit file (pr-str (dissoc (edn/read-string (slurp file)) :reading-files)))
        (let [s2 (:session (project-session/open-project-session root {:sdk test-sdk}))]
          (try
            (is (= :rebuild (:engine-mode @(:state s2))))
            (is (= answer (readings s2)) "never zero readings where they are not known")
            (finally (session/close! s2)))))
      (finally
        (fs/delete-tree root)
        (fs/delete-tree ext)))))
