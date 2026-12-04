(ns kimun.lib.rdf.iri-test
  "Tests for `kimun.lib.rdf.iri`: percent-encoding, the IRI of every kind of
   thing, its inverse `iri->ref`, and the literal rules."
  (:require [clojure.test :refer [deftest is testing]]
            [kimun.kernel.base.ref :as ref]
            [kimun.lib.rdf.iri :as iri]))

(def iris
  "Context → namespace IRI used by these tests."
  {"vocab.prov" "http://www.w3.org/ns/prov#"
   "vocab.ex" "http://example.org/"
   "vocab.ex.deep" "http://example.org/deep/"})

(deftest pct-keeps-unreserved-and-encodes-the-rest
  (is (= "abc-XYZ_0.9~" (iri/pct "abc-XYZ_0.9~")))
  (is (= "a%2Fb%20c%3A%23" (iri/pct "a/b c:#")))
  (is (= "%C3%B1and%C3%BA" (iri/pct "ñandú")))
  (doseq [s ["a/b c" "ñandú" "at:src/x.clj#[:defn \"f\"]" "%25" ""]]
    (is (= s (iri/unpct (iri/pct s))))))

(deftest iris-of-every-kind
  (is (= "http://www.w3.org/ns/prov#Agent" (iri/term-iri iris "vocab.prov/Agent")))
  (is (= "urn:kimun:term:Decision" (iri/term-iri iris "Decision")))
  (is (= "urn:kimun:term:other%2FX" (iri/term-iri iris "other/X")))
  (is (= "urn:kimun:term:kimun.architecture%2Fin-ring" (iri/term-iri {} "kimun.architecture/in-ring")))
  (is (= "urn:kimun:prop:abc" (iri/prop-iri "abc")))
  (is (= "urn:kimun:agent:reading%20kimun%2Fa.clj%3A3" (iri/agent-iri "reading kimun/a.clj:3")))
  (is (= "urn:kimun:context:kimun.provenance" (iri/context-iri "kimun.provenance")))
  (is (= "urn:kimun:context:a%20b" (iri/context-iri "a b")))
  (is (= "urn:kimun:vocab:how" (iri/vocab :how)))
  (is (= "urn:kimun:ref:at%3Asrc%2Fa.clj" (iri/node-iri iris {:anchor {:path "src/a.clj" :locator []}})))
  (is (= "urn:kimun:ref:files%3Asrc%2F%2A%2A%2F%2A.cljc" (iri/node-iri iris {:files "src/**/*.cljc"})))
  (is (= "urn:kimun:prop:p1" (iri/node-iri iris {:proposition "p1"})))
  (is (= "http://xmlns.com/foaf/0.1/Person" (iri/node-iri iris {:term "http://xmlns.com/foaf/0.1/Person" :iri true})))
  (is (nil? (iri/node-iri iris "a literal"))))

(deftest iri->ref-inverts-every-rule
  (testing "terms, with and without a context IRI"
    (doseq [t ["Decision" "vocab.prov/Agent" "other/X" "kimun.architecture/in-ring" "ñandú y más"]]
      (is (= {:kind :term :name t} (iri/iri->ref iris (iri/term-iri iris t))) t))
    (testing "the longest namespace wins"
      (is (= {:kind :term :name "vocab.ex.deep/Y"} (iri/iri->ref iris "http://example.org/deep/Y")))
      (is (= {:kind :term :name "vocab.ex/Z"} (iri/iri->ref iris "http://example.org/Z")))))
  (testing "references go back through kimun.kernel.base.ref"
    (doseq [r ["at:src/a.clj" "at:src/a.clj#[:defn \"f\"]" "files:src/**/*.cljc" "generated:docs/x.md"
               "doc:docs/a.md" "view:mapa"]]
      (is (= r (ref/render (iri/iri->ref iris (iri/ref-iri r)))) r)))
  (is (= {:kind :proposition :id "abc"} (iri/iri->ref (iri/prop-iri "abc"))))
  (is (= {:kind :agent :by "jp"} (iri/iri->ref (iri/agent-iri "jp"))))
  (is (= {:kind :context :name "a b"} (iri/iri->ref (iri/context-iri "a b"))))
  (is (= {:kind :vocab :name "declared"} (iri/iri->ref (iri/vocab "declared"))))
  (is (= {:kind :iri :iri "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"}
         (iri/iri->ref "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"))))

(deftest literal-rules
  (let [xsd #(str "http://www.w3.org/2001/XMLSchema#" %)]
    (is (= {:lex "hola"} (iri/literal "hola")))
    (is (= {:lex "42" :datatype (xsd "integer")} (iri/literal 42)))
    (is (= {:lex "1.5" :datatype (xsd "double")} (iri/literal 1.5)))
    (is (= {:lex "NaN" :datatype (xsd "double")} (iri/literal ##NaN)))
    (is (= {:lex "INF" :datatype (xsd "double")} (iri/literal ##Inf)))
    (is (= {:lex "true" :datatype (xsd "boolean")} (iri/literal true)))
    (is (= {:lex "draft" :datatype "urn:kimun:vocab:keyword"} (iri/literal :draft)))
    (is (= {:lex "st/draft" :datatype "urn:kimun:vocab:keyword"} (iri/literal :st/draft)))
    (is (= {:lex "2026-11-30" :datatype (xsd "date")} (iri/literal {:literal "2026-11-30" :datatype "xsd:date"})))
    (is (= {:lex "x"} (iri/literal {:literal "x" :datatype "xsd:string"})))
    (is (= {:lex "creador" :lang "es"} (iri/literal {:literal "creador" :lang "es"})))
    (is (= {:lex "POINT(1 2)" :datatype "http://www.opengis.net/ont/geosparql#wktLiteral"}
           (iri/literal {:literal "POINT(1 2)" :datatype "http://www.opengis.net/ont/geosparql#wktLiteral"})))
    (is (nil? (iri/literal 1/3)))
    (is (nil? (iri/literal nil)))))

(deftest addresses-live-under-the-store-that-owns-them
  (let [iris {:store-iri "urn:kimun:store:kimun:" :store-prefix "kimun"
              :store-links {"desk" "urn:kimun:store:desk:"}}]
    (testing "a model is qualified by its store"
      (is (= "urn:kimun:store:kimun:st/TaskDoc" (iri/term-iri iris "st/TaskDoc")))
      (is (= "urn:kimun:store:kimun:st/TaskDoc" (iri/term-iri iris "kimun:st/TaskDoc")))
      (is (= "urn:kimun:store:desk:st/TaskDoc" (iri/term-iri iris "desk:st/TaskDoc"))))
    (testing "every form keeps the grammar's / @ # and encodes its segments"
      (is (= "urn:kimun:store:kimun:st/TaskDoc/@status" (iri/term-iri iris "st/TaskDoc/@status")))
      (is (= "urn:kimun:store:kimun:st/TaskDoc/t-1/history/0" (iri/term-iri iris "st/TaskDoc/t-1/history/0")))
      (is (= "urn:kimun:store:kimun:st/TaskDoc/t-1#Plan%20de%20trabajo"
             (iri/term-iri iris "st/TaskDoc/t-1#Plan de trabajo")))
      (is (= "urn:kimun:store:desk:se/UI.view" (iri/term-iri iris "desk:se/UI.view")))
      (is (= "urn:kimun:store:kimun:se/UI.view" (iri/node-iri iris {:term "se/UI.view"}))))
    (testing "iri->ref reads every address back; the local store drops its prefix"
      (doseq [s ["st/TaskDoc" "st/TaskDoc/@status" "st/TaskDoc/t-1/history/0"
                 "st/TaskDoc/t-1#Plan de trabajo" "se/UI.view" "desk:st/TaskDoc/t-1#Goal"
                 "desk:se/UI.view"]]
        (is (= (ref/parse s) (iri/iri->ref iris (iri/term-iri iris s))) s))
      (is (= (ref/parse "st/TaskDoc") (iri/iri->ref iris (iri/term-iri iris "kimun:st/TaskDoc")))))
    (testing "a plain term under the store IRI stays a term"
      (is (= "urn:kimun:store:kimun:Local" (iri/term-iri iris "Local")))
      (is (= {:kind :term :name "Local"} (iri/iri->ref iris "urn:kimun:store:kimun:Local")))))
  (testing "without a known store IRI the term rule applies and reads back"
    (is (= "urn:kimun:term:st%2FTaskDoc" (iri/term-iri {} "st/TaskDoc")))
    (is (= {:kind :struct :model "TaskDoc"} (iri/iri->ref {} "urn:kimun:term:st%2FTaskDoc")))
    (is (= "urn:kimun:term:other%3Ast%2FM" (iri/term-iri {} "other:st/M")))))
