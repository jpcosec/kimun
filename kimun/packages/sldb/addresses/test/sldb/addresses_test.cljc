(ns sldb.addresses-test
  "Ring 1 contract of `sldb/addresses`, and its consistency check: SHACL
   accepts well-formed sldb addresses and reports the malformed ones and the
   ones that hang from nothing. kimun reads every address as a plain term."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.interface.ref :as ref]
            [kimun.package-contract.interface :as contracts]
            [kimun.project-session.interface :as project-session]
            [kimun.sdk.interface :as sdk-compose]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.sdk :as shacl-sdk]
            [kimun.test-util.interface :as ktu]))

(def ^:private test-sdk
  "The SDK of the sessions under test: the groups whose functions they name."
  (sdk-compose/compose [shacl-sdk/group] []))

(def ^:private pkg-root "kimun/packages/sldb/addresses")

(def ^:private src-file (str (fs/path pkg-root "src/sldb/addresses.clj")))

(deftest ring-1-contract-test
  (let [manifest (edn/read-string (slurp (str (fs/path pkg-root "pkg.edn"))))
        res (contracts/verify-ring1-package
             {:manifest manifest
              :sources [{:file src-file :text (slurp src-file)}]})]
    (is (true? (:ok res)) (pr-str (:findings res)))))

(deftest kimun-reads-an-address-as-a-plain-term
  (doseq [a ["st/TaskDoc" "st/TaskDoc/@status" "st/TaskDoc/t1/status/0" "st/TaskDoc/t1#Goal"
             "se/UI.view"]]
    (is (= {:kind :term :name a} (ref/parse a)) a))
  (is (= {:kind :term :ns "desk" :name "st/TaskDoc"} (ref/parse "desk:st/TaskDoc"))))

(def ^:private sample
  (str "(ns demo.addresses\n"
       "  (:require [sldb.addresses :as a]\n"
       "            [vocab.rdf :as rdf]))\n"
       "(rdf/type (symbol \"st/TaskDoc\") a/ModelAddress)\n"
       "(a/address (symbol \"st/TaskDoc\") \"st/TaskDoc\")\n"
       "(rdf/type (symbol \"st/TaskDoc/@status\") a/FieldAddress)\n"
       "(a/address (symbol \"st/TaskDoc/@status\") \"st/TaskDoc/@status\")\n"
       "(a/field-of (symbol \"st/TaskDoc/@status\") (symbol \"st/TaskDoc\"))\n"
       "(rdf/type (symbol \"st/TaskDoc/t1\") a/DocumentAddress)\n"
       "(a/address (symbol \"st/TaskDoc/t1\") \"st/TaskDoc/t1\")\n"
       "(a/document-of (symbol \"st/TaskDoc/t1\") (symbol \"st/TaskDoc\"))\n"
       "(rdf/type (symbol \"st/TaskDoc/t1#Goal\") a/SectionAddress)\n"
       "(a/address (symbol \"st/TaskDoc/t1#Goal\") \"st/TaskDoc/t1#Goal\")\n"
       "(a/section-of (symbol \"st/TaskDoc/t1#Goal\") (symbol \"st/TaskDoc/t1\"))\n"
       "(rdf/type (symbol \"se/UI.view\") a/SemanticAddress)\n"
       "(a/address (symbol \"se/UI.view\") \"se/UI.view\")\n"
       "(a/names-concept (symbol \"se/UI.view\") UI.view)\n"))

(def ^:private broken
  (str "(ns demo.broken\n"
       "  (:require [sldb.addresses :as a]\n"
       "            [vocab.rdf :as rdf]))\n"
       ";; a field written where the model goes, and hanging from nothing\n"
       "(rdf/type (symbol \"st/@status\") a/FieldAddress)\n"
       "(a/address (symbol \"st/@status\") \"st/@status\")\n"
       ";; a tag with an empty dotted segment\n"
       "(rdf/type (symbol \"se/UI..view\") a/SemanticAddress)\n"
       "(a/address (symbol \"se/UI..view\") \"se/UI..view\")\n"
       "(a/names-concept (symbol \"se/UI..view\") UI.view)\n"))

(defn- validate [dir]
  (let [s (:session (project-session/open-project-session (str dir) {:sdk test-sdk :memory true}))]
    (try
      (:value (session/eval! s "(validate-shapes)"))
      (finally (session/close! s)))))

(deftest shacl-keeps-the-addresses-consistent
  (let [dir (ktu/temp-dir "sldb-addresses-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "addresses.clj")) (slurp src-file))
    (spit (str (fs/path dir "kimun" "sample.clj")) sample)
    (testing "well-formed addresses that hang from their parents conform"
      (let [res (validate dir)]
        (is (true? (:conforms res)) (pr-str (:results res)))))
    (testing "a malformed address or one hanging from nothing is reported"
      (spit (str (fs/path dir "kimun" "broken.clj")) broken)
      (let [res (validate dir)
            found (set (map (juxt :focus #(some-> (:constraint %) (str/replace #"^sh:" ""))) (:results res)))]
        (is (false? (:conforms res)))
        (is (contains? found ["st/@status" "PatternConstraintComponent"]) (pr-str found))
        (is (contains? found ["st/@status" "MinCountConstraintComponent"]) (pr-str found))
        (is (contains? found ["se/UI..view" "PatternConstraintComponent"]) (pr-str found))))))
