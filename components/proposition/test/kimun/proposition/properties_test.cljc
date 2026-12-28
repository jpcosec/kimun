(ns kimun.proposition.properties-test
  "A context is the properties a series of statements share (JP, 2026-12-29): what a
   statement brings by how it was said, what somebody wrote about it or about a name, each
   with who wrote it, and which statements share a set of properties. Nothing here says
   whether a statement holds."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.proposition.properties :as pp]))

(def ^:private fact "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
(def ^:private other "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb")

(def ^:private props
  [{:id fact :r "d/modo" :a {:term "api"} :b {:term "OAuth"} :context "qa"
    :at {:file "kimun/qa.clj" :line 18} :how :observed :by "reading kimun/qa.clj:10"
    :source {:path "README.md"} :sources [{:path "README.md"} {:path "config/qa.yaml"}]
    :also-at [{:file "kimun/qa.clj" :line 25 :how :observed :by "reading kimun/qa.clj:20"}]}
   {:id other :r "d/modo" :a {:term "api"} :b {:term "SAML"} :context "produccion"
    :at {:file "kimun/produccion.clj" :line 17} :how :observed :by "reading kimun/produccion.clj:9"
    :source {:path "README.md"} :sources [{:path "README.md"}]}
   {:id "j1" :r "d/dice" :a {:anchor {:path "README.md" :locator []}} :b {:proposition fact} :context "qa"
    :at {:file "kimun/qa.clj" :line 17} :how :observed :by "reading kimun/qa.clj:10" :source {:path "README.md"}}
   {:id "w1" :r "vocab.dcterms/subject" :a {:proposition fact} :b {:term "documentacion"} :context "indices"
    :at {:file "kimun/indices.clj" :line 5} :how :declared :by "jp"}
   {:id "w2" :r "vocab.kimun/channel" :a {:proposition fact} :b {:term "documento-leido"} :context "indices"
    :at {:file "kimun/indices.clj" :line 6} :how :declared :by nil}
   {:id "w3" :r "vocab.dcterms/subject" :a {:proposition other} :b {:term "documentacion"} :context "indices"
    :at {:file "kimun/indices.clj" :line 7} :how :declared :by "ana"}
   {:id "w4" :r "vocab.owl/deprecated" :a {:proposition other} :b true :context "indices"
    :at {:file "kimun/indices.clj" :line 8} :how :declared :by "ana"}
   {:id "w5" :r "vocab.dcterms/subject" :a {:proposition "aaaaaaaaaaaa"} :b {:term "corta"} :context "indices"
    :at {:file "kimun/indices.clj" :line 9} :how :declared :by "ana"}
   {:id "c1" :r "vocab.skos/broader" :a {:term "qa"} :b {:term "despliegue"} :context "indices"
    :at {:file "kimun/indices.clj" :line 10} :how :declared :by "jp"}
   {:id "c2" :r "vocab.skos/broader" :a {:term "produccion"} :b {:term "qa"} :context "indices"
    :at {:file "kimun/indices.clj" :line 11} :how :declared :by "jp"}])

(defn- pairs [rows] (mapv (juxt :property :value) rows))

(deftest the-language-of-a-source-is-read-from-its-kind-of-file
  (is (= {:language "Markdown" :from ".md"} (pp/source-language "docs/README.md")))
  (is (= {:language "YAML" :from ".yml"} (pp/source-language "config/qa.YML")))
  (is (= {:language "Python" :from ".py"} (pp/source-language "src/a.b/c.py")))
  (is (= {:language ".zzz" :from ".zzz"} (pp/source-language "x.zzz")) "a kind kimun has no name for keeps its ending")
  (is (nil? (pp/source-language "Makefile")))
  (is (nil? (pp/source-language "a.dir/Makefile"))))

(deftest what-a-statement-brings-by-how-it-was-said
  (let [b (pp/brought (first props))]
    (is (= [["context" "qa"]
            ["how" "observed"]
            ["reader" "kimun/qa.clj:10"]
            ["reader" "kimun/qa.clj:20"]
            ["declared-at" "kimun/qa.clj"]
            ["source" "README.md"]
            ["source" "config/qa.yaml"]
            ["source-language" "Markdown"]
            ["source-language" "YAML"]]
           (pairs b)))
    (is (= [18 25] (:lines (first (filter #(= "declared-at" (:property %)) b)))))
    (is (= ".md" (:from (first (filter #(= "source-language" (:property %)) b))))))
  (testing "a declared one brings who signed it, and no source"
    (is (= [["context" "indices"] ["how" "declared"] ["by" "jp"] ["declared-at" "kimun/indices.clj"]]
           (pairs (pp/brought (nth props 3)))))
    (is (= [["context" "indices"] ["how" "declared"] ["declared-at" "kimun/indices.clj"]]
           (pairs (pp/brought (nth props 4)))) "an unsigned one has no author to bring")))

(deftest what-was-written-about-a-statement-each-with-who-wrote-it
  (let [{:keys [brought written shortened]} (pp/properties props {:proposition fact})]
    (is (= "qa" (:value (first brought))))
    (is (= [{:property "vocab.dcterms/subject" :value "documentacion" :node {:term "documentacion"} :by "jp"
             :declared-at {:file "kimun/indices.clj" :line 5} :context "indices" :id "w1"}
            {:property "vocab.kimun/channel" :value "documento-leido" :node {:term "documento-leido"} :by nil
             :declared-at {:file "kimun/indices.clj" :line 6} :context "indices" :id "w2"}]
           written)
        "the statement that joins it to its source has it as B: it is not a property of it")
    (is (= ["w5"] (map :id shortened)) "one that names it by the start of its id is told apart, not counted")
    (is (= "aaaaaaaaaaaa" (:given (first shortened)))))
  (testing "of a statement nobody says now, only what is written about it"
    (is (= {:brought [] :written [] :shortened []} (pp/properties props {:proposition "cccccccccccccccc"})))))

(deftest what-is-said-about-a-context
  (let [{:keys [brought written origin]} (pp/properties props {:term "qa"})]
    (is (= [] brought))
    (is (= [["vocab.skos/broader" "despliegue"]] (pairs written)) "only where the name is A")
    (is (= {:statements 2 :files ["kimun/qa.clj"]} origin) "and it is the context of origin of two statements"))
  (is (nil? (:origin (pp/properties props {:term "despliegue"}))) "a name no statement was written in"))

(deftest the-statements-that-share-a-set-of-properties
  (let [ids (fn [& specs] (mapv :id (:results (pp/sharing props (mapv pp/spec specs)))))]
    (is (= [fact other "j1"] (ids "source=README.md")))
    (is (= [fact "j1"] (ids "source=README.md" "context=qa")))
    (is (= [fact other] (ids "vocab.dcterms/subject=documentacion")))
    (is (= [fact other] (ids "dcterms/subject=documentacion")) "a vocabulary kimun brings, by its short name")
    (is (= [fact] (ids "dcterms/subject=documentacion" "kimun/channel=documento-leido" "source-language=YAML")))
    (is (= [other] (ids "owl/deprecated=true")))
    (is (= [fact] (ids "reader=kimun/qa.clj:20")))
    (is (= [fact "j1"] (ids "declared-at=kimun/qa.clj")))
    (is (= [fact] (ids "declared-at=kimun/qa.clj:25")))
    (is (= [] (ids "dcterms/subject=nada")))
    (is (= [] (ids "skos/broader=qa")) "what is said of a name is not carried to the statements written under it: that is a later cut"))
  (testing "the answer says which properties it asked for, as it read them"
    (is (= [{:property "source" :value "README.md"} {:property "vocab.dcterms/subject" :value "documentacion"}]
           (:properties (pp/sharing props [(pp/spec "source=README.md") (pp/spec "dcterms/subject=documentacion")])))))
  (testing "a property is NAME=VALUE, and a name without / is one of those a statement brings"
    (is (= {:property "context" :value "a=b"} (pp/spec "context=a=b")))
    (is (= :cli/usage (try (pp/spec "context") (catch Exception e (:type (ex-data e))))))
    (is (= :cli/usage (try (pp/spec "=qa") (catch Exception e (:type (ex-data e))))))
    (is (= :cli/usage (try (pp/spec "colour=red") (catch Exception e (:type (ex-data e))))))))
