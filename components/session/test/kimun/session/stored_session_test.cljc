(ns kimun.session.stored-session-test
  "A session over the stored graph: warm open (`:noop`, `:incremental-files`,
   `:rebuild`), what is only said in the session and is never published, and the
   `--engine` option."
  (:require [babashka.fs :as fs]
            [babashka.process :as proc]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.session.session :as session]
            [kimun.project-session.interface :as project-session]
            [kimun.test-util.interface :as ktu]
            [kimun.watermark.interface :as watermark]))

(defn- git!
  "Runs git command `args` in `dir`, throwing on non-zero exit."
  [dir & args]
  (let [res (apply proc/shell {:dir (str dir) :out :string :err :string :continue true} "git" args)]
    (when-not (zero? (:exit res))
      (throw (ex-info (str "git failed: " (:err res)) {:args args :res res})))
    res))

(defn- init-sample-git-project!
  "Creates a temp git repository with governed `kimun/` declarations, a reader,
   and two sample documents committed to git."
  []
  (let [dir (ktu/temp-dir "kimun-engine-proj-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "kimun" "model.clj"))
          (str "(ns eng.model {:iri \"https://example.org/eng/\"})\n"
               "(relation mentions \"Doc mentions term\")\n"
               "(relation depends-on \"Declared dependency\")\n"
               "(depends-on web api)\n"
               "(reading (files \"docs/*.md\")\n"
               "  (fn [{:keys [path text]}]\n"
               "    (doseq [[_ target] (re-seq #\"@([A-Za-z0-9_-]+)\" text)]\n"
               "      (mentions path (symbol target)))))\n"))
    (spit (str (fs/path dir "docs" "alpha.md")) "# Alpha\nRefs @SvcOne.\n")
    (spit (str (fs/path dir "docs" "beta.md")) "# Beta\nRefs @SvcTwo.\n")
    (git! dir "init")
    (git! dir "config" "user.name" "Test")
    (git! dir "config" "user.email" "test@example.com")
    (git! dir "add" ".")
    (git! dir "commit" "-m" "initial")
    dir))

(defn- prop-b-values
  "Extracts scalar or `:term` identifier values from proposition `:b` nodes."
  [props]
  (into #{}
        (map (fn [p]
               (let [b (:b p)]
                 (if (and (map? b) (contains? b :term))
                   (:term b)
                   b))))
        props))

(deftest warm-open-noop-and-incremental-files-test
    (let [proj (init-sample-git-project!)]
      (testing "First open builds the database with watermark; second open short-circuits on :noop without creating seen.edn"
        (let [r1 (project-session/open-project-session proj {:engine :database})
              s1 (:session r1)]
          (try
            (is (= :database (project-session/session-backend s1)))
            (is (= :rebuild (:engine-mode @(:state s1))))
            (let [b-vals (prop-b-values (:propositions (:db (session/snapshot s1))))]
              (is (contains? b-vals "SvcOne"))
              (is (contains? b-vals "SvcTwo")))
            (finally
              (session/close! s1))))
        (is (not (fs/exists? (fs/path proj ".kimun" "seen.edn"))))
        (let [r2 (project-session/open-project-session proj {:engine :database})
              s2 (:session r2)]
          (try
            (is (= :noop (:engine-mode @(:state s2))))
            (let [b-vals (prop-b-values (:propositions (:db (session/snapshot s2))))]
              (is (contains? b-vals "SvcOne"))
              (is (contains? b-vals "SvcTwo")))
            (finally
              (session/close! s2)))))

      (testing "Modifying alpha.md and deleting beta.md triggers :incremental-files, retracts old observed props, preserves declarations, and logs PROV activity"
        (spit (str (fs/path proj "docs" "alpha.md")) "# Alpha\nRefs @SvcThree.\n")
        (fs/delete (fs/path proj "docs" "beta.md"))
        (let [r3 (project-session/open-project-session proj {:engine "database" :actor "tester"})
              s3 (:session r3)]
          (try
            (is (= :incremental-files (:engine-mode @(:state s3))))
            (is (= ["docs/alpha.md"] (:changed-files @(:state s3))))
            (is (= ["docs/beta.md"] (:deleted-files @(:state s3))))
            (let [props3 (:propositions (:db (session/snapshot s3)))
                  b-vals (prop-b-values props3)
                  acts (session/activities s3)]
              (is (contains? b-vals "SvcThree"))
              (is (not (contains? b-vals "SvcOne")))
              (is (not (contains? b-vals "SvcTwo")))
              (is (contains? b-vals "api"))
              (is (= 1 (count acts)))
              (is (= "tester" (:actor (first acts)))))
            (finally
              (session/close! s3))))
        (testing "Subsequent warm open immediately after incremental update is :noop with updated graph"
          (let [r4 (project-session/open-project-session proj {:engine :database})
                s4 (:session r4)]
            (try
              (is (= :noop (:engine-mode @(:state s4))))
              (let [b-vals (prop-b-values (:propositions (:db (session/snapshot s4))))]
                (is (contains? b-vals "SvcThree"))
                (is (not (contains? b-vals "SvcOne"))))
              (finally
                (session/close! s4))))))))

(deftest engine-option-test
  (testing "Explicit --engine memory works even when .kimun/database exists, and unknown engine fails cleanly"
    (let [proj (init-sample-git-project!)]
      (fs/create-dirs (fs/path proj ".kimun" "database"))
      (let [{:keys [session]} (project-session/open-project-session proj {:engine "memory"})]
        (try
          (is (= :memory (project-session/session-backend session)))
          (finally (session/close! session))))
      (let [e (try (project-session/open-project-session proj {:engine "nonexistent-pg"})
                   (catch clojure.lang.ExceptionInfo e e))]
        (is (= :engine/unsupported (:type (ex-data e))))
        (is (= "Unknown engine `nonexistent-pg`. Use memory, database or auto" (ex-message e))))
      (doseq [[opts backend] [[{:engine :auto} :database] [{:engine "Database" :memory true} :database]
                              [{:memory true} :memory] [{} :database]]]
        (let [{:keys [session]} (project-session/open-project-session proj opts)]
          (try
            (is (= backend (project-session/session-backend session)) (pr-str opts))
            (finally (session/close! session))))))))

(deftest only-the-changed-file-is-read-again
  (let [proj (init-sample-git-project!)
        open #(project-session/open-project-session proj {:engine :database})]
    (session/close! (:session (open)))
    (spit (str (fs/path proj "docs" "alpha.md")) "# Alpha\nRefs @SvcNine.\n")
    (let [{:keys [session]} (open)]
      (try
        (is (= :incremental-files (:engine-mode @(:state session))))
        (is (= ["docs/alpha.md"] (:changed-files @(:state session))))
        (finally (session/close! session))))))

(defn- with-database-session
  "Calls `f` with a session of `proj` opened over its database, and closes it."
  [proj f]
  (let [s (:session (project-session/open-project-session proj {:engine :database}))]
    (try (f s) (finally (session/close! s)))))

(defn- mentioned
  "What `s` answers by `d-q` for the term objects of every proposition."
  [s]
  (into #{}
        (map #(subs (first %) (count "term:")))
        (:value (session/eval! s "(d-q '[:find ?t :where [?p :prop/b ?b] [?b :entity/id ?t]])"))))

(deftest what-is-transacted-in-a-session-is-not-stored
  (let [proj (init-sample-git-project!)
        stored (with-database-session proj #(:db (session/snapshot %)))]
    (testing "transact!, assert-prop and d-transact! stay in the session, where d-q sees them"
      (with-database-session
        proj
        (fn [s]
          (session/transact! s [{:op :assert :r "mentions" :a "docs/alpha.md" :b 'ByTransact :context "eng.model"}])
          (session/eval! s "(assert-prop \"eng.model/mentions\" \"docs/alpha.md\" 'ByAssert)")
          (session/eval! s "(d-transact! [{:op :assert :r \"eng.model/mentions\" :a \"docs/alpha.md\" :b 'ByDTransact}])")
          (is (= #{"api" "SvcOne" "SvcTwo" "ByTransact" "ByAssert" "ByDTransact"} (mentioned s))))))
    (testing "reopened, the database holds what the files say"
      (with-database-session
        proj
        (fn [s]
          (is (= :noop (:engine-mode @(:state s))))
          (is (= stored (:db (session/snapshot s)))))))))

(deftest a-later-publication-does-not-carry-what-was-transacted
  (let [proj (init-sample-git-project!)]
    (with-database-session
      proj
      (fn [s]
        (session/transact! s [{:op :assert :r "mentions" :a "docs/alpha.md" :b 'SessionOnly :context "eng.model"}])
        (spit (str (fs/path proj "docs" "beta.md")) "# Beta\nRefs @SvcThree.\n")
        (project-session/apply-incremental-files! (project-session/project-root proj) s
                                                  #{"docs/beta.md"} ["docs/beta.md"] {})
        (is (= #{"api" "SvcOne" "SvcThree" "SessionOnly"} (mentioned s))
            "the session sees both the file and what it transacted")
        (testing "nor does an activity, which publishes without a db"
          (session/publish! s {:activity {:id "a1" :at "2026-12-24T00:00:00Z" :actor "t"}})
          (is (= #{"api" "SvcOne" "SvcThree" "SessionOnly"} (mentioned s))))))
    (with-database-session
      proj
      (fn [s]
        (is (= #{"api" "SvcOne" "SvcThree"} (mentioned s)))
        (is (some #{"a1"} (map :id (session/activities s))))))))

(def ^:private loaded
  {:file "kimun/extra.clj"
   :text "(ns eng.extra (:require [eng.model]))\n(eng.model/depends-on web LoadedInSession)\n"})

(deftest what-is-loaded-in-a-session-is-not-stored
  (doseq [engine [:database :memory]]
    (testing (name engine)
      (let [proj (init-sample-git-project!)
            {:keys [session]} (project-session/open-project-session proj {:engine engine})
            from-files (:db (session/snapshot session))
            stands (fn [db] (some #(= {:term "LoadedInSession"} (:b %)) (:propositions db)))]
        (try
          (session/load-sources! session [{:file "kimun/model.clj"
                                           :text (slurp (str (fs/path proj "kimun" "model.clj")))}
                                          loaded])
          (is (stands (:db (session/snapshot session))))
          (is (not (stands (session/file-db session)))
              ":db holds what the session said, :file-db what the files say")
          (spit (str (fs/path proj "docs" "beta.md")) "# Beta\nRefs @SvcThree.\n")
          (project-session/apply-incremental-files! (project-session/project-root proj) session
                                                    #{"docs/beta.md"} ["docs/beta.md"] {})
          (is (stands (:db (session/snapshot session))) "said again over the next version")
          (is (not (stands (session/file-db session))))
          (finally (session/close! session)))
        (is (some? from-files))
        (when (= :database engine)
          (with-database-session proj
            (fn [s] (is (not (stands (:db (session/snapshot s))))))))))))
