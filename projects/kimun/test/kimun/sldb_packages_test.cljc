(ns kimun.sldb-packages-test
  "Integration tests verifying SLDB multi-ring packaging over Kimun core
   (`sldb/onto`, `sldb/addresses`, `sldb/docs`, `sldb/cli`, `sldb/migrate`), ring order, package-local
   contract suites, synthetic SLDB_1 corpus round-trips, and quarantined JSON migrations."
  (:require [babashka.fs :as fs]
            [cheshire.core :as json]
            [clojure.test :refer [deftest is testing]]
            [clojure.test :as t]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.package-contract.interface :as contracts]
            [kimun.pkg.interface.resolver :as resolver]
            [kimun.project-session.interface :as project-session]
            [kimun.project-writer.interface.sdk :as project-writer-sdk]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [project-writer-sdk/group] []))

(load-file "kimun/packages/sldb/docs/src/sldb/docs.cljc")
(load-file "kimun/packages/sldb/cli/src/sldb/cli.cljc")
(load-file "kimun/packages/sldb/migrate/src/sldb/migrate.cljc")

(load-file "kimun/packages/sldb/onto/test/sldb/onto_test.cljc")
(load-file "kimun/packages/sldb/addresses/test/sldb/addresses_test.cljc")
(load-file "kimun/packages/sldb/docs/test/sldb/docs_test.cljc")
(load-file "kimun/packages/sldb/cli/test/sldb/cli_test.cljc")
(load-file "kimun/packages/sldb/migrate/test/sldb/migrate_test.cljc")

(defn- write-synthetic-corpus!
  "Writes an isolated synthetic SLDB_1 evaluation workspace under `dir` using
   `sldb/onto` and `sldb/docs` projections."
  [dir]
  (let [docs-mod (find-ns 'sldb.docs)
        onto-src (slurp "kimun/packages/sldb/onto/src/sldb/onto.clj")
        proj-src @(ns-resolve docs-mod 'projections-clj)]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs" "items"))
    (fs/create-dirs (fs/path dir "docs" "reviews"))
    (spit (str (fs/path dir "kimun" "onto.clj")) onto-src)
    (spit (str (fs/path dir "kimun" "projections.clj")) proj-src)
    (spit (str (fs/path dir "docs" "items" "item-alpha.md"))
          (str "---\n"
               "id: item-alpha\n"
               "status: open\n"
               "tags:\n"
               "- type.eval.work_item\n"
               "depends_on: []\n"
               "---\n\n"
               "# Alpha base\n\n"
               "## Summary\n\n"
               "Base item summary for synthetic anchor checks.\n"))
    (spit (str (fs/path dir "docs" "items" "task-beta.md"))
          (str "---\n"
               "id: task-beta\n"
               "status: active\n"
               "owner: alice\n"
               "tags:\n"
               "- type.eval.work_item.task\n"
               "depends_on:\n"
               "- WorkItemDoc:item-alpha\n"
               "---\n\n"
               "# Beta task\n\n"
               "## Goal\n\n"
               "Demonstrate synthetic evaluation across sldb and kimun.\n\n"
               "## Summary\n\n"
               "Derived item referencing item-alpha.\n\n"
               "## Extra Notes\n\n"
               "Unmodeled section text.\n"))
    (spit (str (fs/path dir "docs" "items" "task-gamma.md"))
          (str "---\n"
               "id: task-gamma\n"
               "status: open\n"
               "owner: bob\n"
               "tags: []\n"
               "depends_on:\n"
               "- WorkItemDoc:missing-item\n"
               "---\n\n"
               "# Gamma dangling task\n\n"
               "## Goal\n\n"
               "Verify dangling reference reporting in both engines.\n"))
    (spit (str (fs/path dir "docs" "reviews" "review-beta.md"))
          (str "---\n"
               "id: review-beta\n"
               "subject: doc:SpecTaskDoc:task-beta@sha256:0000000000000000000000000000000000000000000000000000000000000000\n"
               "verdict: accepted\n"
               "---\n\n"
               "# Review for Beta task\n"))
    dir))

(deftest pkg-check-verifies-sldb-multi-ring-topology
  (let [chk (resolver/check-project "." {})
        order-idx (into {} (map-indexed (fn [i id] [id i])) (:order chk))
        by-id (into {} (map (juxt :id identity)) (:packages chk))]
    (is (true? (:ok chk)) (pr-str (:findings chk)))
    (is (= {:bundled 23 :project 9 :locked 0} (:by-origin chk)))
    (is (= 1 (get-in by-id ['sldb/addresses :ring])))
    (is (< (get order-idx 'sldb/onto) (get order-idx 'sldb/docs)))
    (is (< (get order-idx 'sldb/docs) (get order-idx 'sldb/cli)))
    (is (< (get order-idx 'sldb/docs) (get order-idx 'sldb/migrate)))
    (is (true? (get-in by-id ['sldb/migrate :quarantine?])))
    (is (string? (get-in by-id ['sldb/migrate :retire-when])))))

(deftest sldb-package-local-contract-suites-pass
  (testing "each SLDB package satisfies its own ring contract verifier"
    (is (true? (some? (find-ns 'sldb.onto-test))))
    (is (true? (some? (find-ns 'sldb.docs-test))))
    (is (true? (some? (find-ns 'sldb.cli-test))))
    (is (true? (some? (find-ns 'sldb.migrate-test))))
    (sldb.onto-test/ring-1-contract-test)
    (sldb.addresses-test/ring-1-contract-test)
    (sldb.docs-test/ring-3-contract-test)
    (sldb.cli-test/ring-4-contract-test)
    (sldb.migrate-test/ring-4-contract-test)))

(deftest sldb-address-dialect-is-declared-by-sldb-and-checked-by-shacl
  (sldb.addresses-test/kimun-reads-an-address-as-a-plain-term)
  (sldb.addresses-test/shacl-keeps-the-addresses-consistent))

(deftest sldb-synthetic-corpus-ingestion-shacl-and-roundtrip
  (let [dir (ktu/temp-dir "kimun-sldb-eval-")
        _ (write-synthetic-corpus! dir)
        {:keys [session]} (project-session/open-project-session (str dir) {:sdk test-sdk :memory true})
        snap-db (:db (session/snapshot session))
        eval-fn (ns-resolve 'sldb.docs 'evaluate-corpus)
        cli-check (ns-resolve 'sldb.cli 'check-cmd)
        cli-status (ns-resolve 'sldb.cli 'status-cmd)
        cli-export (ns-resolve 'sldb.cli 'export-cmd)
        rep (:value (session/eval! session '(projection-report)))
        eval-res (eval-fn snap-db (project-session/repo-files dir) (project-session/project-reader dir))
        beta-deps (set (:value (session/eval! session
                                               '(q '[:find [?bid ...]
                                                     :where
                                                     [?p :prop/r "vocab.dcterms/requires"]
                                                     [?p :prop/a-id "anchor:docs/items/task-beta.md"]
                                                     [?p :prop/b-id ?bid]]))))]
    (is (= 4 (:files rep)))
    (is (= 4 (:read rep)))
    (is (= [] (:findings rep)))
    (is (contains? beta-deps "anchor:docs/items/item-alpha.md"))
    ;; Dangling WorkItemDoc:missing-item triggers SHACL ClassConstraintComponent violation on task-gamma
    ;; (across SpecTaskShape and inherited superclass WorkItemShape)
    (is (false? (:conforms rep)))
    (is (= 2 (count (:violations rep))))
    (is (every? #(= "at:docs/items/task-gamma.md" (:focus %)) (:violations rep)))
    (is (every? #(= "sh:ClassConstraintComponent" (:constraint %)) (:violations rep)))
    ;; Zero uncataloged round-trip losses and lossless extraction/re-render across synthetic corpus
    (is (= [] (:uncataloged-losses eval-res)))
    (let [beta-rt (first (filter #(= "docs/items/task-beta.md" (:path %)) (:roundtrips eval-res)))]
      ;; `## Extra Notes` is not declared by the template: it enters no field, so a
      ;; render from the fields drops it and the report says so
      (is (= [false [:extra-unmodeled-sections]] ((juxt :exact? :losses) beta-rt)))
      (is (= "Derived item referencing item-alpha."
             (some #(when (= (:path beta-rt) (:path %)) (get (:payload %) "summary")) (:docs eval-res)))))
    ;; Ring 4 CLI envelope commands execute over live corpus
    (let [c-env (cli-check {:db snap-db :repo-paths (project-session/repo-files dir) :read-now (project-session/project-reader dir)})
          s-env (cli-status {:root "."})
          e-env (cli-export {:db snap-db})]
      (is (true? (:ok c-env)) (pr-str c-env))
      (is (true? (:ok s-env)) (pr-str s-env))
      (is (true? (:ok e-env)) (pr-str e-env)))))

(deftest sldb-migrator-converts-v1-v2-exports-and-knowledge-nodes
  (let [mig-exp (ns-resolve 'sldb.migrate 'migrate-semantic-export)
        mig-kn (ns-resolve 'sldb.migrate 'migrate-knowledge-node)
        v1-payload (json/parse-string (slurp "projects/kimun/test/kimun/graph/sldb_kgdb_semantic_export.v1.json"))
        v2-payload (assoc-in v1-payload ["contract" "version"] 2)
        kn-payload {"nodes" [{"identity" {"node_id" "n1" "node_type" "SpecTask"}
                              "edges" [{"target_id" "n2" "relation_type" "requires"}]}]}
        r1 (mig-exp v1-payload)
        r2 (mig-exp v2-payload)
        rkn (mig-kn kn-payload)
        bad (mig-exp {"contract" {"name" "other" "version" 9}})]
    (is (true? (:ok r1)) (pr-str r1))
    (is (= 1 (get-in r1 [:data :contract-version])))
    (is (pos? (get-in r1 [:data :summary :ops])))
    (is (seq (get-in r1 [:data :lost])))
    (is (true? (:ok r2)) (pr-str r2))
    (is (= 2 (get-in r2 [:data :contract-version])))
    (is (true? (:ok rkn)) (pr-str rkn))
    (is (= 1 (get-in rkn [:data :summary :nodes])))
    (is (false? (:ok bad)))
    (is (= "sldb/unsupported-export" (get-in bad [:error :type])))))
