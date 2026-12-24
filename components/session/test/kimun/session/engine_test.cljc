(ns kimun.session.engine-test
  "Tests for Ring 2 persistent, incremental, swappable EngineStore contract,
   lossless tx-maps->db hydration, warm Datalevin open (`:noop`, `:incremental-files`,
   `:rebuild`), `--engine` CLI option, and PG/LPG standard mappings."
  (:require [babashka.fs :as fs]
            [babashka.process :as proc]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.datalevin.interface :as datalevin]
            [kimun.host.interface :as host]
            [kimun.query.interface.datalog :as datalog]
            [kimun.package-contract.interface :as contracts]
            [kimun.session.engine :as engine]
            [kimun.session.engine-mappings :as engine-mappings]
            [kimun.session.session :as session]
            [kimun.project-session.interface :as project-session]
            [kimun.test-util.interface :as ktu]
            [kimun.watermark.interface :as watermark]))

(defmacro ^:private with-datalevin
  "Runs `body` only when the local Datalevin pod binary is available."
  [label & body]
  `(if (datalevin/available?)
     (do ~@body)
     (println (str "SKIPPED (no local Datalevin pod): " ~label))))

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
    (with-datalevin "contracts-verify-ring2-datalevin"
      (testing "Datalevin EngineStore satisfies DerivedEngine contract"
        (let [dir (ktu/temp-dir "kimun-contract-dtlv-")
              eng (engine/make-datalevin-engine {:dir dir :host host/host})]
          (try
            (is (= :datalevin (engine/engine-kind eng)))
            (is (satisfies? engine/EngineStore eng))
            (is (:ok (contracts/verify-ring2-engine eng sample-db q-spec)))
            (finally
              (engine/close-engine! eng))))))))

(deftest warm-open-noop-and-incremental-files-test
  (with-datalevin "warm-open-noop-and-incremental-files"
    (let [proj (init-sample-git-project!)]
      (testing "First open builds Datalevin DB with watermark; second open short-circuits on :noop without creating seen.edn"
        (let [r1 (project-session/open-project-session proj {:datalevin true})
              s1 (:session r1)]
          (try
            (is (= :datalevin (project-session/session-backend s1)))
            (is (= :rebuild (:engine-mode @(:state s1))))
            (let [b-vals (prop-b-values (:propositions (:db (session/snapshot s1))))]
              (is (contains? b-vals "SvcOne"))
              (is (contains? b-vals "SvcTwo")))
            (finally
              (session/close! s1))))
        (is (not (fs/exists? (fs/path proj ".kimun" "seen.edn"))))
        (let [r2 (project-session/open-project-session proj {:datalevin true})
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
        (let [r3 (project-session/open-project-session proj {:engine "datalevin" :actor "tester"})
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
          (let [r4 (project-session/open-project-session proj {:engine :datalevin})
                s4 (:session r4)]
            (try
              (is (= :noop (:engine-mode @(:state s4))))
              (let [b-vals (prop-b-values (:propositions (:db (session/snapshot s4))))]
                (is (contains? b-vals "SvcThree"))
                (is (not (contains? b-vals "SvcOne"))))
              (finally
                (session/close! s4)))))))))

(deftest engine-option-and-standard-mappings-test
  (testing "Explicit --engine memory works even when .kimun/datalevin exists, and unknown engine fails cleanly"
    (let [proj (init-sample-git-project!)]
      (fs/create-dirs (fs/path proj ".kimun" "datalevin"))
      (let [{:keys [session]} (project-session/open-project-session proj {:engine "memory"})]
        (try
          (is (= :memory (project-session/session-backend session)))
          (finally (session/close! session))))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unknown engine"
                            (project-session/open-project-session proj {:engine "nonexistent-pg"})))))

  (testing "Standard PG (Direct Mapping) and LPG (RDF-star -> Neo4j) projections emit expected rows and nodes"
    (let [kdb0 (db/transact (db/empty-db) host/host
                            [{:op :def-relation :relation "depends-on" :doc "Deps"}
                             {:op :def-relation :relation "approved-by" :doc "Review"}
                             {:op :assert :r "depends-on" :a 'svc.web :b 'svc.api :how :observed :source {:path "docs/a.md"}}])
          p0 (first (:propositions kdb0))
          kdb (db/transact kdb0 host/host
                           [{:op :assert :r "approved-by" :a {:proposition (:id p0)} :b 'jp}])
          act (watermark/prov-activity host/host {:actor "jp" :retract-sources ["docs/a.md"] :asserted-ids [(:id p0)]})
          pg (engine-mappings/db->pg-rows kdb {:activities [act]})
          lpg (engine-mappings/db->lpg-graph kdb {:activities [act]})
          prop-nodes (filter #(some #{"Proposition"} (:labels %)) (:nodes lpg))]
      (is (= 2 (count (:propositions pg))))
      (is (= 1 (count (:activities pg))))
      (is (some #(= "docs/a.md" (:source_file %)) (:propositions pg)))
      (is (= 2 (count prop-nodes)))
      (is (some #(= "DEPENDS_ON" (:type %)) (:relationships lpg)))
      (is (some #(= "WAS_ASSOCIATED_WITH" (:type %)) (:relationships lpg))))))

(deftest compact-v3-lossless-storage-roundtrip-test
  (testing "db->compact-storage -> compact-storage->db preserves full db across direct :ref/:str, reified :declared, and metadata"
    (let [kdb0 (db/transact (db/empty-db) host/host
                            [{:op :def-relation :relation "depends-on" :context "eng" :doc "Dep" :how :declared :by "jp"}
                             {:op :def-relation :relation "tagged" :context "eng" :doc "Tag"}
                             {:op :def-relation :relation "mentions" :context "eng" :doc "Mentions"}
                             {:op :def-type :name "DocType" :spec {:kind :markdown} :context "eng"}
                             {:op :def-view :name "arch" :doc "View" :spec {:hierarchy "svc" :relations ["depends-on"]} :context "eng"}
                             {:op :def-projection :name "card" :doc "Card" :spec {:class "Card" :shape "CardShape" :template "# {{title}}\n" :fields {"eng/title" {:placement :frontmatter :key "title"}}} :context "eng"}
                             {:op :def-plugin :name "audit" :spec {:doc "Audit"} :context "eng"}
                             {:op :def-command :plugin "audit" :name "check" :spec {:doc "Check"} :context "eng"}
                             {:op :def-hook :name "on-change" :doc "Hook" :spec {:on #{:manual} :effect :calculate :scope :calculate :run (fn [_] nil)} :context "eng"}
                             {:op :def-context :context "eng" :iri "https://example.org/eng/"}
                             {:op :def-store-namespace :prefix "st" :iri "https://example.org/st/" :context "eng"}
                             {:op :def-store-link :prefix "ext" :iri "https://example.org/ext/" :context "eng"}
                             {:op :assert :r "depends-on" :a 'web :b 'api :context "eng" :how :declared :by "jp"}
                             {:op :assert :r "tagged" :a 'web :b "v2" :context "eng" :how :observed :by "reading r.clj:1" :source {:path "docs/a.md"}}
                             {:op :assert :r "mentions" :a "docs/a.md" :b 'SvcOne :context "eng" :how :observed :by "reading r.clj:2" :source {:path "docs/a.md"} :sources [{:path "docs/a.md"}]}
                             {:op :bind-type :target 'web :type "DocType" :context "eng"}])
          p0 (first (:propositions kdb0))
          kdb (db/transact kdb0 host/host
                           [{:op :assert :r "depends-on" :a {:proposition (:id p0)} :b 'Core :replaces "old-1" :why "promoted" :context "eng"}])
          compact (datalog/db->compact-storage host/host kdb)
          hydrated (datalog/compact-storage->db host/host (:meta-kv compact) (:files-kv compact)
                                                ;; simulate pulled reified props from tx-data
                                                (let [ents-by-id (reduce (fn [m e]
                                                                           (if-let [id (:entity/id e)]
                                                                             (update m id #(merge (or % {}) e))
                                                                             m))
                                                                         {}
                                                                         (:tx-data compact))
                                                      provs-by-id (into {} (keep (fn [m] (when-let [id (:prov/id m)] [id m]))) (:tx-data compact))]
                                                  (mapv (fn [m]
                                                          (-> m
                                                              (update :prop/a #(get ents-by-id (second %)))
                                                              (update :prop/b #(get ents-by-id (second %)))
                                                              (update :prop/prov #(get provs-by-id (second %)))))
                                                        (filter :prop/r (:tx-data compact)))))]
      (is (= kdb hydrated))
      (is (= {"mentions" #{:ref} "tagged" #{:str}} (:direct-rels compact)))
      (is (= #{"depends-on" "isa"} (:reified-rels compact)))
      (is (not-any? :prop/edn (:tx-data compact)))
      (is (not-any? :entity/label (:tx-data compact))))))

(deftest compact-v3-shared-subject-retraction-query-rewrite-and-swap-test
  (with-datalevin "compact-v3-shared-subject-and-swap"
    (let [dir (ktu/temp-dir "kimun-v3-proj-")
          dtlv-dir (fs/path dir ".kimun" "datalevin")]
      (fs/create-dirs (fs/path dir "kimun"))
      (fs/create-dirs (fs/path dir "docs"))
      (spit (str (fs/path dir "kimun" "model.clj"))
            (str "(ns v3.model)\n"
                 "(relation isa \"A is a B.\")\n"
                 "(relation has-status \"A status B.\")\n"
                 "(relation note \"A note B.\")\n"
                 "(note SharedNode declared-keep)\n"
                 "(reading (files \"docs/*.md\")\n"
                 "  (fn [{:keys [path text]}]\n"
                 "    (isa SharedNode Doc)\n"
                 "    (when (clojure.string/includes? text \"alpha\")\n"
                 "      (has-status SharedNode Open))\n"
                 "    (when (clojure.string/includes? text \"beta\")\n"
                 "      (has-status SharedNode Closed))\n"
                 "    (when (clojure.string/includes? text \"done2\")\n"
                 "      (has-status SharedNode Done))))\n"))
      (spit (str (fs/path dir "docs" "a.md")) "alpha\n")
      (spit (str (fs/path dir "docs" "b.md")) "beta\n")
      (git! dir "init")
      (git! dir "config" "user.name" "Test")
      (git! dir "config" "user.email" "test@example.com")
      (git! dir "add" ".")
      (git! dir "commit" "-m" "init")

      (let [{:keys [session]} (project-session/open-project-session dir {:datalevin true})]
        (try
          (let [eng (:engine @(:state session))
                db0 (:db (session/snapshot session))]
            ;; Direct Datalevin query rewrite returns both Open and Closed statuses
            (is (= #{["term:SharedNode" "term:Open"] ["term:SharedNode" "term:Closed"]}
                   (engine/query-engine eng '[:find ?t ?s :where
                                              [?p1 :prop/r "v3.model/isa"] [?p1 :prop/a-id ?t] [?p1 :prop/b-id "term:Doc"]
                                              [?p2 :prop/r "v3.model/has-status"] [?p2 :prop/a-id ?t] [?p2 :prop/b-id ?s]]
                                        [])))
            ;; Hydrated fallback query (uses :proposition/how) returns :declared + :observed
            (is (= #{[:declared "declared-keep"]}
                   (engine/query-engine eng '[:find ?how ?bl :where
                                              [?p :prop/r "v3.model/note"] [?p :proposition/how ?how]
                                              [?p :prop/b ?b] [?b :term/name ?bl]]
                                        [])))
            (is (:ok (contracts/verify eng db0))))
          (finally
            (session/close! session))))

      ;; Verify atomic swap left NO leftover .next-* / .old-* dirs
      (let [kimun-meta-names (mapv #(str (fs/file-name %)) (filter fs/directory? (fs/list-dir (fs/path dir ".kimun"))))]
        (is (= ["datalevin"] kimun-meta-names)))

      ;; Edit docs/a.md so Open retracts while shared (isa SharedNode Doc), beta's Closed, and declared note stay intact
      (spit (str (fs/path dir "docs" "a.md")) "done2\n")
      (let [{:keys [session]} (project-session/open-project-session dir {:datalevin true})]
        (try
          (let [eng (:engine @(:state session))
                db1 (:db (session/snapshot session))]
            (is (= :incremental-files (:engine-mode @(:state session))))
            (is (= #{["term:SharedNode" "term:Done"] ["term:SharedNode" "term:Closed"]}
                   (engine/query-engine eng '[:find ?t ?s :where
                                              [?p1 :prop/r "v3.model/isa"] [?p1 :prop/a-id ?t] [?p1 :prop/b-id "term:Doc"]
                                              [?p2 :prop/r "v3.model/has-status"] [?p2 :prop/a-id ?t] [?p2 :prop/b-id ?s]]
                                        [])))
            (is (= #{["declared-keep"]}
                   (engine/query-engine eng '[:find ?bl :where
                                              [?p :prop/r "v3.model/note"] [?p :prop/b ?b] [?b :term/name ?bl]]
                                        []))))
          (finally
            (session/close! session))))
      (testing "engine/compact-dir! compacts populated v3 LMDB dir cleanly and keeps warm :noop"
        (is (false? (:compacted? (engine/compact-dir! (str (fs/path dir ".kimun" "nope"))))))
        (let [comp-res (engine/compact-dir! {:dir dtlv-dir :host host/host})]
          (is (true? (:compacted? comp-res)))
          (is (pos? (:bytes-before comp-res)))
          (is (pos? (:bytes-after comp-res))))
        (let [{:keys [session]} (project-session/open-project-session dir {:datalevin true})]
          (try
            (let [eng (:engine @(:state session))
                  db1 (:db (session/snapshot session))]
              (is (= :noop (:engine-mode @(:state session))))
              (is (contains? (prop-b-values (:propositions db1)) "Done"))
              (is (:ok (contracts/verify-ring2-engine eng db1
                                                      '[:find [?a ...] :where [?p :prop/r "v3.model/has-status"] [?p :prop/a-id ?a]]))))
            (finally
              (session/close! session)))))
      (is (fs/directory? dtlv-dir)))))
