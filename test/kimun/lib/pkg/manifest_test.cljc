(ns kimun.lib.pkg.manifest-test
  "Unit tests for `kimun.lib.pkg.manifest`: valid manifests per ring (1-4),
   Ring 0 rejection, capability constraints, quarantine rules, Ring 1
   required fields, and SHA-256 format checks."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.lib.pkg.manifest :as manifest]))

(defn- valid-ring1 []
  {:id 'acme/onto
   :ring 1
   :version "0.1.0"
   :default-prefix "acme"
   :iri "https://example.org/acme#"
   :requires {'vocab/dcterms "1.0.0"}
   :provides {:ontologies ['acme/onto] :shapes ['acme/ThingShape]}
   :sha256 (apply str (repeat 64 "a"))})

(deftest valid-manifests-per-ring
  (testing "Ring 1..4 manifests with matching capabilities pass cleanly"
    (is (empty? (manifest/validate-manifest (valid-ring1))))
    (is (empty? (manifest/validate-manifest
                 {:id 'acme/index
                  :ring 2
                  :version "0.1.0"
                  :requires {'acme/onto "0.1.0"}
                  :provides {:engines ['acme/lucene] :indexes ['acme/idx]}})))
    (is (empty? (manifest/validate-manifest
                 {:id 'acme/docs
                  :ring 3
                  :version "0.1.0"
                  :requires {'acme/onto "0.1.0" 'acme/index "0.1.0"}
                  :provides {:projections ['acme/doc] :models ['acme/Task] :hooks ['acme/guard]}})))
    (is (empty? (manifest/validate-manifest
                 {:id 'acme/cli
                  :ring 4
                  :version "0.1.0"
                  :requires {'acme/docs "0.1.0"}
                  :provides {:commands ['acme/cmd] :migrators ['acme/legacy]}
                  :quarantine? true
                  :retire-when "Retire once legacy migrator is replaced"})))))

(deftest ring-zero-and-invalid-rings-rejected
  (let [r0 (manifest/validate-manifest (assoc (valid-ring1) :ring 0))
        r5 (manifest/validate-manifest {:id 'acme/x :ring 5 :version "1.0.0"})
        rs (manifest/validate-manifest {:id 'acme/x :ring "1" :version "1.0.0"})]
    (is (some #(= :pkg/ring-zero-closed (:code %)) r0))
    (is (some #(= :pkg/invalid-ring (:code %)) r5))
    (is (some #(= :pkg/invalid-ring (:code %)) rs))))

(deftest disallowed-capabilities-per-ring
  (testing "Faces rejected in Ring 1; ontologies rejected in Ring 4"
    (let [f1 (manifest/validate-manifest (assoc (valid-ring1) :provides {:faces ['acme/cli]}))
          f4 (manifest/validate-manifest {:id 'acme/cli :ring 4 :version "1.0.0"
                                          :provides {:ontologies ['acme/o]}})]
      (is (some #(= :pkg/disallowed-capability (:code %)) f1))
      (is (some #(= :pkg/disallowed-capability (:code %)) f4)))))

(deftest quarantine-rules-enforced
  (testing ":quarantine? true allowed only in Ring 4 and requires :retire-when"
    (is (some #(= :pkg/quarantine-outside-ring-4 (:code %))
              (manifest/validate-manifest
               {:id 'acme/docs :ring 3 :version "1.0.0" :quarantine? true :retire-when "x"})))
    (is (some #(= :pkg/missing-retire-when (:code %))
              (manifest/validate-manifest
               {:id 'acme/cli :ring 4 :version "1.0.0" :quarantine? true})))
    (is (empty? (manifest/validate-manifest
                 {:id 'acme/cli :ring 4 :version "1.0.0"
                  :quarantine? true :retire-when "after v2 rollout"})))))

(deftest ring-1-requires-iri-prefix-and-valid-sha256
  (let [missing-iri (manifest/validate-manifest (dissoc (valid-ring1) :iri))
        missing-pfx (manifest/validate-manifest (dissoc (valid-ring1) :default-prefix))
        bad-sha (manifest/validate-manifest (assoc (valid-ring1) :sha256 "abc123"))]
    (is (some #(= :pkg/invalid-iri (:code %)) missing-iri))
    (is (some #(= :pkg/invalid-prefix (:code %)) missing-pfx))
    (is (some #(= :pkg/invalid-sha256 (:code %)) bad-sha))))

(deftest read-manifest-parses-or-returns-error
  (is (= {:ok {:id 'a/b :ring 1}} (manifest/read-manifest "{:id a/b :ring 1}")))
  (is (= :pkg/invalid-manifest (get-in (manifest/read-manifest "[1 2 3]") [:error :code])))
  (is (= :pkg/invalid-manifest (get-in (manifest/read-manifest "{:unclosed") [:error :code]))))
