(ns kimun.session.engine-test
  "Tests for Ring 2 persistent, incremental, swappable EngineStore contract,
   lossless tx-maps->db hydration, warm database open (`:noop`, `:incremental-files`,
   `:rebuild`), `--engine` CLI option, and PG/LPG standard mappings."
  (:require [babashka.fs :as fs]
            [babashka.process :as proc]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.database.interface :as database]
            [kimun.host.interface :as host]
            [kimun.query.interface.datalog :as datalog]
            [kimun.package-contract.interface :as contracts]
            [kimun.session.engine :as engine]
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

(deftest lossless-db-tx-maps-roundtrip-test
  (testing "db -> db->tx-data -> tx-maps->db preserves full canonical db including notes, projections, views, hooks, and contexts"
    (let [kdb0 (db/transact (db/empty-db) host/host
                            [{:op :def-relation :relation "depends-on" :context "eng" :doc "Dependency" :how :declared :by "jp"}
                             {:op :def-relation :relation "mentions" :context "eng" :doc "Mentions"}
                             {:op :def-type :name "DocType" :spec {:kind :markdown} :context "eng"}
                             {:op :def-view :name "arch" :doc "Architecture view" :spec {:hierarchy "svc" :relations ["depends-on"]} :context "eng"}
                             {:op :def-projection :name "card" :doc "Card projection" :spec {:class "Card" :shape "CardShape" :template "# {{title}}\n" :fields {"eng/title" {:placement :frontmatter :key "title"}}} :context "eng"}
                             {:op :def-plugin :name "audit" :spec {:doc "Audit"} :context "eng"}
                             {:op :def-command :plugin "audit" :name "check" :spec {:doc "Run check"} :context "eng"}
                             {:op :def-hook :name "on-change" :doc "On change hook" :spec {:on #{:manual} :effect :calculate :scope :calculate :run (fn [_] nil)} :context "eng"}
                             {:op :def-context :context "eng" :iri "https://example.org/eng/"}
                             {:op :def-store-namespace :prefix "st" :iri "https://example.org/st/" :context "eng"}
                             {:op :def-store-link :prefix "ext" :iri "https://example.org/ext/" :context "eng"}
                             {:op :assert :r "depends-on" :a 'web :b 'api :context "eng" :how :declared :by "jp"}
                             {:op :assert :r "mentions" :a "docs/alpha.md" :b 'SvcOne :context "eng" :how :observed :source {:path "docs/alpha.md"}}
                             {:op :bind-type :target 'web :type "DocType" :context "eng"}])
          p0 (first (:propositions kdb0))
          kdb (db/transact kdb0 host/host
                           [{:op :assert :r "depends-on" :a {:proposition (:id p0)} :b 'Core :replaces "old-1" :why "promoted" :context "eng"}])
          tx (datalog/db->tx-data host/host kdb)
          hydrated (datalog/tx-maps->db tx)]
      (is (= kdb hydrated))
      (is (= "docs/alpha.md" (some :prop/source-file tx)))
      (is (= "old-1" (:replaces (last (:propositions hydrated))))))))

(deftest contracts-verify-ring2-engines-test
  (let [sample-db (db/transact (db/empty-db) host/host
                               [{:op :def-relation :relation "rel" :doc "Rel"}
                                {:op :assert :r "rel" :a 'x :b 'y}])
        q-spec '[:find [?a ...] :where [?p :prop/r "rel"] [?p :prop/a-id ?a]]]
    (testing "Memory EngineStore satisfies DerivedEngine contract"
      (let [eng (engine/make-memory-engine host/host)]
        (is (= :memory (engine/engine-kind eng)))
        (is (satisfies? engine/EngineStore eng))
        (is (:ok (contracts/verify-ring2-engine eng sample-db q-spec)))))
    (testing "Database EngineStore satisfies DerivedEngine contract"
      (let [dir (ktu/temp-dir "kimun-contract-db-")
            eng (engine/make-database-engine {:dir (str dir)})]
        (try
          (is (= :database (engine/engine-kind eng)))
          (is (:ok (contracts/verify-ring2-engine eng sample-db q-spec)))
          (finally
            (engine/close-engine! eng)
            (fs/delete-tree dir)))))))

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
                  acts (engine/list-activities (:engine @(:state s3)))]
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
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unknown engine"
                            (project-session/open-project-session proj {:engine "nonexistent-pg"}))))))

(defn- rich-db
  "A db with every kind of node, note and declaration."
  []
  (let [db0 (db/transact (db/empty-db) host/host
                         [{:op :def-relation :relation "depends-on" :context "eng" :doc "Dep" :how :declared :by "jp"}
                          {:op :def-relation :relation "mentions" :context "eng" :doc "Mentions"}
                          {:op :def-type :name "DocType" :spec {:kind :markdown} :context "eng"}
                          {:op :def-view :name "arch" :doc "View" :spec {:hierarchy "svc" :relations ["depends-on"]} :context "eng"}
                          {:op :def-plugin :name "audit" :spec {:doc (apply str (repeat 9000 "long "))} :context "eng"}
                          {:op :def-command :plugin "audit" :name "check" :spec {:doc "Check"} :context "eng"}
                          {:op :def-context :context "eng" :iri "https://example.org/eng/"}
                          {:op :def-store-link :prefix "ext" :iri "https://example.org/ext/" :context "eng"}
                          {:op :assert :r "depends-on" :a 'web :b 'api :context "eng" :how :declared :by "jp" :at {:file "kimun/m.clj" :line 3}}
                          {:op :assert :r "depends-on" :a 'web :b 'api :context "eng" :how :declared :by "jp" :at {:file "kimun/n.clj" :line 4} :reason "twice"}
                          {:op :assert :r "mentions" :a "docs/a.md" :b 'SvcOne :context "eng" :how :observed :by "r" :source {:path "docs/a.md"} :sources [{:path "docs/a.md"}]}
                          {:op :assert :r "mentions" :a "docs/a.md" :b 7 :context "eng" :how :observed :at {:file "docs/a.md" :line 2}}
                          {:op :bind-type :target 'web :type "DocType" :context "eng"}])
        p0 (first (:propositions db0))]
    (db/transact db0 host/host
                 [{:op :assert :r "depends-on" :a {:proposition (:id p0)} :b 'Core :replaces "old-1" :why "promoted" :context "eng"}])))

(deftest what-is-published-is-hydrated-again-and-history-stays
  (let [dir (ktu/temp-dir "kimun-engine-db-")
        db0 (rich-db)
        db1 (db/retract-source-files db0 ["docs/a.md"])
        open #(engine/make-database-engine {:dir (str dir)})
        ids (fn [v] (set (map first (database/q '[:find ?id :where [?p :prop/r _] [?p :prop/id ?id]] v))))]
    (try
      (let [eng (open)]
        (engine/apply-delta! eng {:db-after db0 :full-sync? true})
        (engine/close-engine! eng))
      (let [conn (database/open {:storage-dir (str dir)})
            t0 (:t (database/db conn))
            eng (open)]
        (is (= db0 (engine/hydrate-db eng)))
        (engine/apply-delta! eng {:db-after db1})
        (engine/close-engine! eng)
        (is (= (set (map :id (:propositions db1))) (ids (database/db conn))))
        (is (= (set (map :id (:propositions db0))) (ids (database/db conn t0))) "the publication before")
        (database/close! conn))
      (let [eng (open)]
        (is (= db1 (engine/hydrate-db eng)))
        (engine/close-engine! eng))
      (finally (fs/delete-tree dir)))))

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
          (engine/apply-delta! (:engine @(:state s))
                               {:activity {:id "a1" :at "2026-12-24T00:00:00Z" :actor "t"}})
          (is (= #{"api" "SvcOne" "SvcThree" "SessionOnly"} (mentioned s))))))
    (with-database-session
      proj
      (fn [s]
        (is (= #{"api" "SvcOne" "SvcThree"} (mentioned s)))
        (is (some #{"a1"} (map :id (engine/list-activities (:engine @(:state s))))))))))

(deftest hydrating-from-disk-gives-the-published-db
  (let [dir (ktu/temp-dir "kimun-hydrate-db-")
        kdb0 (db/transact (db/empty-db) host/host
                          [{:op :def-relation :relation "rel" :context "eng" :doc "Rel"}
                           {:op :def-relation :relation "says" :context "eng" :doc "Says" :kind :datatype}
                           {:op :assert :r "eng/rel" :a 'web :b {:anchor {:path "src/a.clj" :locator [:fn "f"]}}
                            :context "eng" :how :declared :by "jp" :at {:file "kimun/m.clj" :line 3}}
                           {:op :assert :r "eng/says" :a {:files "docs/*.md"} :b "text" :context "eng" :how :observed
                            :source {:path "docs/a.md"} :at {:file "docs/a.md" :line 1}}
                           {:op :assert :r "eng/says" :a {:generated {:path "out.md"}} :b {:literal "hola" :lang "es"}
                            :context "eng"}])
        p0 (first (:propositions kdb0))
        kdb (db/transact kdb0 host/host
                         [{:op :assert :r "eng/rel" :a 'web :b {:anchor {:path "src/a.clj" :locator [:fn "f"]}}
                           :context "eng" :at {:file "kimun/n.clj" :line 9} :reason "again"}
                          {:op :assert :r "eng/rel" :a {:proposition (:id p0)} :b [(symbol "x") (symbol "y")]
                           :replaces "old-1" :why "promoted" :context "eng"}])
        with-engine (fn [f]
                      (let [eng (engine/make-database-engine {:dir (str dir)})]
                        (try (f eng) (finally (engine/close-engine! eng)))))]
    (try
      (with-engine #(engine/apply-delta! % {:db-after kdb :full-sync? true :watermark {:files {} :head "h"}}))
      (with-engine #(is (= kdb (engine/hydrate-db %))))
      (finally (fs/delete-tree dir)))))
