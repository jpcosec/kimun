(ns kimun.package-contract.core-test
  "Tests for executable Ring 1-4 package contracts (`kimun.package-contract.core`)
   and uniform Ring 3 projection adapters (`views`, `analysis.io`, `spec-export`,
   `models.projection`)."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.host.interface :as host]
            [kimun.graph-analysis.interface.graph-analysis :as analysis-io]
            [kimun.declaration.interface :as declare]
            [kimun.typed-document.interface :as typed-document]
            [kimun.notation.interface.spec-export :as spec-export]
            [kimun.notation.interface.spec-read :as spec-read]
            [kimun.package-contract.core :as contracts]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.views.interface.views :as views]
            [kimun.envelope.interface :as envelope]
            [kimun.project-session.interface :as project-session]))

(def ^:private sample-db
  "Compact sample DB used to test Ring 2 engines and Ring 3 projections."
  (-> (db/empty-db)
      (db/transact host/host
                   [{:op :def-relation :relation "depends_on" :context "app" :doc "A depends on B." :at nil}
                    {:op :assert :r "app/depends_on"
                     :a {:term "UI.view.dashboard"} :b {:term "UI.view.panel"}
                     :context "app" :how :declared :by "tester" :at {:file "kimun/app.clj" :line 4}}
                    {:op :assert :r "app/depends_on"
                     :a {:term "UI.view.panel"} :b {:term "UI.core"}
                     :context "app" :how :declared :by "tester" :at {:file "kimun/app.clj" :line 5}}])))

(deftest ring-1-contract-verifies-clean-load-and-rejects-undeclared
  (testing "bundled vocab/dcterms manifest + source passes Ring 1 contract"
    (let [manifest (edn/read-string (slurp "resources/kimun/vocab/packages/dcterms/pkg.edn"))
          src (slurp "resources/kimun/vocab/dcterms.clj")
          res (contracts/verify-ring1-package
               {:manifest manifest
                :sources [{:file "resources/kimun/vocab/dcterms.clj" :text src}]})]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (true? (get-in res [:checks :deterministic])))
      (is (true? (get-in res [:checks :clean-load])))))

  (testing "undeclared relation in source fails Ring 1 clean-load check"
    (let [manifest {:id 'demo/bad :ring 1 :version "0.1.0" :default-prefix "demo" :iri "urn:kimun:demo:"}
          bad-src "(ns demo.core {:iri \"urn:kimun:demo:\"})\n(mystery-rel demo/A demo/B)\n"
          res (contracts/verify-ring1-package
               {:manifest manifest
                :sources [{:file "kimun/bad.clj" :text bad-src}]})]
      (is (false? (:ok res)))
      (is (false? (get-in res [:checks :clean-load]))))))

(deftest ring-2-engines-pass-rebuild-contract
  (testing "Datalog derived engine rebuilds cleanly after reset!"
    (let [eng (contracts/make-datalog-engine)
          res (contracts/verify-ring2-engine
               eng sample-db '[:find [?a ...] :where [?p :prop/r "app/depends_on"] [?p :prop/a-id ?a]])]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (= #{"term:UI.view.dashboard" "term:UI.view.panel"} (set (:result res))))))

  (testing "RDF/TriG derived engine rebuilds cleanly after reset!"
    (when (fs/exists? (semantic/python-path))
      (let [eng (contracts/make-rdf-engine)
            res (contracts/verify-ring2-engine
                 eng sample-db "SELECT ?s WHERE { ?s ?p ?o } ORDER BY ?s")]
        (is (true? (:ok res)) (pr-str (:findings res)))
        (is (true? (get-in res [:checks :rebuilt-equal])))))))

(deftest ring-3-projections-pass-uniform-contract
  (testing "views/projection-descriptor satisfies Ring 3 contract"
    (let [res (contracts/verify-ring3-projection
               views/projection-descriptor sample-db (db/empty-db) {:spec {:hierarchy "UI"}})]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (= "sin-nodos" (:empty-reason ((:project views/projection-descriptor) (db/empty-db) {:spec {:hierarchy "UI"}}))))))

  (testing "analysis-io/projection-descriptor satisfies Ring 3 contract"
    (let [res (contracts/verify-ring3-projection
               analysis-io/projection-descriptor sample-db (db/empty-db) {})]
      (is (true? (:ok res)) (pr-str (:findings res)))))

  (testing "spec-export/projection-descriptor satisfies Ring 3 contract"
    (let [res (contracts/verify-ring3-projection
               spec-export/projection-descriptor sample-db (db/empty-db)
               {:notation "statechart" :read-spec spec-read/read-spec})]
      (is (true? (:ok res)) (pr-str (:findings res)))))

  (testing "typed-document/ring3-descriptor over NoteDoc fixture satisfies Ring 3 contract"
    (let [{:keys [session]} (project-session/open-project-session "test/fixtures/projection" {:memory true})
          snap-db (:db (session/snapshot session))
          desc (typed-document/ring3-descriptor snap-db "NoteDoc")
          sample-fields {"id" "note-contract"
                         "status" "active"
                         "title" "Contract Note"
                         "body" "Body text."}
          res (contracts/verify-ring3-projection desc snap-db (db/empty-db) {:fields sample-fields})]
      (is (true? (:ok res)) (pr-str (:findings res)))
      (is (= "sin-proyeccion" (:empty-reason ((:project desc) (db/empty-db) {:fields sample-fields}))))
      (is (= "campos-vacios" (:empty-reason ((:project desc) snap-db {:fields {}})))))))

(deftest ring-4-contract-validates-envelope-and-quarantine
  (let [ok-env (envelope/ok "pkg check" {:data {:ok true}})
        err-env (envelope/failure :pkg/bad "nope" {:x 1} 2)
        valid-q {:id 'sldb/migrate :ring 4 :version "0.1.0"
                 :quarantine? true :retire-when "remove after SLDB v1 decommission"}
        invalid-q {:id 'sldb/migrate :ring 4 :version "0.1.0" :quarantine? true}]
    (is (true? (:ok (contracts/verify-ring4-face {:manifest valid-q
                                                  :ok-response ok-env
                                                  :error-response err-env}))))
    (let [bad (contracts/verify-ring4-face {:manifest invalid-q
                                            :ok-response ok-env})]
      (is (false? (:ok bad))))))
