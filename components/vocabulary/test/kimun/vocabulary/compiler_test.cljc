(ns kimun.vocabulary.compiler-test
  "Unit tests for pure RDF vocabulary compiler `kimun.vocabulary.compiler` over
   `test/fixtures/vocab/mini.ttl`."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.graph.interface.db :as db]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.rdf.interface.turtle :as turtle]
            [kimun.vocabulary.compiler :as vocab]
            [kimun.session.interface.session :as session]))

(def ^:private rdf-ns "http://www.w3.org/1999/02/22-rdf-syntax-ns#")
(def ^:private rdfs-ns "http://www.w3.org/2000/01/rdf-schema#")
(def ^:private owl-ns "http://www.w3.org/2002/07/owl#")

(def ^:private stub-known-vocabs
  {rdf-ns "rdf"
   rdfs-ns "rdfs"
   owl-ns "owl"})

(def ^:private stub-known-relations
  {(str rdf-ns "type") {:prefix "rdf" :local "type" :kind :property}
   (str rdf-ns "first") {:prefix "rdf" :local "first" :kind :property}
   (str rdf-ns "rest") {:prefix "rdf" :local "rest" :kind :property}
   (str rdfs-ns "label") {:prefix "rdfs" :local "label" :kind :annotation}
   (str rdfs-ns "comment") {:prefix "rdfs" :local "comment" :kind :annotation}})

(defn- available? []
  (try (semantic/health (semantic/engine)) true
       (catch clojure.lang.ExceptionInfo e
         (when (System/getenv "CI") (throw e))
         false)))

(deftest compile-mini-vocab-handles-all-features-deterministically
  (when (available?)
    (let [en (semantic/engine)
          ttl (slurp "test/fixtures/vocab/mini.ttl")
          triples (:triples (semantic/triples en ttl :turtle))
          opts {:prefix "mini"
                :iri "http://example.org/mini#"
                :source "test/fixtures/vocab/mini.ttl"
                :source-sha256 "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                :url "http://example.org/mini#"
                :author "Mini Author"
                :known-vocabs stub-known-vocabs
                :known-relations stub-known-relations}
          r1 (vocab/compile-vocab triples opts)
          r2 (vocab/compile-vocab triples opts)
          txt (:source-text r1)
          rels-by-local (into {} (map (juxt :local identity) (:relations r1)))
          lost-cats (set (map :what (:lost r1)))]
      (is (= txt (:source-text r2)) "double compile yields identical bytes")
      (is (= :object (get-in rels-by-local ["linksTo" :kind])))
      (is (= :datatype (get-in rels-by-local ["count" :kind])))
      (is (= :annotation (get-in rels-by-local ["note" :kind])))
      (is (= :property (get-in rels-by-local ["tag" :kind])))
      (is (= :property (get-in rels-by-local ["bothProp" :kind])) "object+datatype conflict resolves to :property")
      (is (contains? lost-cats :property-kind-conflict))
      (is (contains? lost-cats :annotation-with-non-literal) "ex:note with IRI object rejected by R/A/B")
      (is (contains? lost-cats :bnode-cycle) "cyclic blank node reference recorded as lost")
      (is (str/includes? txt "(ns vocab.mini\n"))
      (is (str/includes? txt ":how :observed :by \"Mini Author\""))
      (is (str/includes? txt ":origin \"compilado desde http://example.org/mini# 0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\""))
      (is (str/includes? txt "#iri \"http://example.org/mini#\""))
      (is (str/includes? txt "#xsd/integer \"7\""))
      (is (str/includes? txt "#lang/es \"Cosa A\""))
      (is (str/includes? txt "#typed [\"POINT(1 2)\" \"http://www.opengis.net/ont/geosparql#wktLiteral\"]"))
      (is (str/includes? txt "[vocab.mini/ThingA vocab.mini/ThingB]"))
      (is (not (str/includes? txt "c1")) "cyclic bnodes omitted")
      (is (some? (re-find #"_[0-9a-f]{20}" txt)) "canonical _<20hex> bnode emitted")
      (is (str/includes? txt "rdf/first") "malformed rdf:List stays as rdf:first"))))

(deftest an-instance-of-a-subclass-of-property-is-a-relation
  (let [ex "http://example.org/api#"
        t (fn [s p o] {:s {:iri s} :p {:iri p} :o {:iri o}})
        a (str rdf-ns "type")
        sub (str rdfs-ns "subClassOf")
        r (vocab/compile-vocab
           [(t (str ex "Link") sub (str rdf-ns "Property"))
            (t (str ex "TemplatedLink") sub (str ex "Link"))
            (t (str ex "Part") sub (str owl-ns "ObjectProperty"))
            ;; a cycle of subclasses ends, and is no property
            (t (str ex "A") sub (str ex "B"))
            (t (str ex "B") sub (str ex "A"))
            (t (str ex "expects") a (str ex "Link"))
            (t (str ex "search") a (str ex "TemplatedLink"))
            (t (str ex "partOf") a (str ex "Part"))
            (t (str ex "thing") a (str ex "A"))]
           {:prefix "api" :iri ex :known-vocabs stub-known-vocabs
            :known-relations (assoc stub-known-relations sub {:prefix "rdfs" :local "subClassOf" :kind :property})})]
    (is (= [["expects" :property] ["partOf" :object] ["search" :property]]
           (mapv (juxt :local :kind) (:relations r))))
    (is (= [] (:lost r)))))

(deftest the-compiled-hydra-declares-its-central-relations
  (let [rels (vocab/read-declared-relations (slurp "resources/kimun/vocab/hydra.clj"))
        locals (set (map :local (vals rels)))]
    (is (= 42 (count locals)))
    (is (every? locals ["expects" "returns" "supportedOperation" "supportedProperty" "apiDocumentation"]))))

(deftest the-compiled-earl-declares-its-relations-and-terms
  (let [text (slurp "resources/kimun/vocab/earl.clj")]
    (is (= #{"assertedBy" "info" "mainAssertor" "mode" "outcome" "pointer" "result" "subject" "test"}
           (set (map :local (vals (vocab/read-declared-relations text))))))
    (doseq [term ["Assertion" "TestCase" "TestResult" "passed" "failed"]]
      (is (str/includes? text (str "(rdf/type vocab.earl/" term " ")) term))))

(deftest read-declared-relations-and-session-roundtrip
  (when (available?)
    (let [en (semantic/engine)
          ttl (slurp "test/fixtures/vocab/mini.ttl")
          triples (:triples (semantic/triples en ttl :turtle))
          rdf-stub "(ns vocab.rdf \"RDF.\" {:iri \"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" :how :observed :by \"W3C\"})\n(relation type \"rdf:type\")\n(relation first \"rdf:first\")\n(relation rest \"rdf:rest\")\n"
          rdfs-stub "(ns vocab.rdfs \"RDFS.\" {:iri \"http://www.w3.org/2000/01/rdf-schema#\" :how :observed :by \"W3C\"})\n(relation label \"rdfs:label\" {:kind :annotation})\n(relation comment \"rdfs:comment\" {:kind :annotation})\n"
          owl-stub "(ns vocab.owl \"OWL.\" {:iri \"http://www.w3.org/2002/07/owl#\" :how :observed :by \"W3C\"})\n"
          compiled (vocab/compile-vocab triples {:prefix "mini"
                                                 :iri "http://example.org/mini#"
                                                 :author "Mini Author"
                                                 :known-vocabs stub-known-vocabs
                                                 :known-relations stub-known-relations})
          parsed-rels (vocab/read-declared-relations (:source-text compiled))]
      (is (= "mini" (get-in parsed-rels ["http://example.org/mini#linksTo" :prefix])))
      (is (= :object (get-in parsed-rels ["http://example.org/mini#linksTo" :kind])))
      (let [sess (session/open {:sources [{:file "rdf.clj" :text rdf-stub}
                                          {:file "rdfs.clj" :text rdfs-stub}
                                          {:file "owl.clj" :text owl-stub}
                                          {:file "mini.clj" :text (:source-text compiled)}]})
            d (:db (session/snapshot sess))
            mini-props (db/q d {:context "vocab.mini"})
            exported (turtle/compile-db d {:contexts #{"vocab.mini"} :format :turtle :provenance? false :relation-meta? false})
            lost-triples (set (keep :triple (:lost compiled)))
            kept-triples (remove lost-triples triples)
            expected-nt (str/join "\n"
                                  (map (fn [t]
                                         (let [fmt-t (fn [x]
                                                       (cond
                                                         (contains? x :iri) (str "<" (:iri x) ">")
                                                         (contains? x :bnode) (str "_:" (:bnode x))
                                                         :else (turtle/nt-term
                                                                (cond-> {:lex (:literal x)}
                                                                  (:lang x) (assoc :lang (:lang x))
                                                                  (:datatype x) (assoc :datatype (:datatype x))))))]
                                           (str (fmt-t (:s t)) " " (fmt-t (:p t)) " " (fmt-t (:o t)) " .")))
                                       kept-triples))
            iso (semantic/isomorphic en {:text (:text exported) :format :turtle}
                                   {:text (str expected-nt "\n") :format :nt})]
        (is (every? #(= :observed (:how %)) mini-props))
        (is (every? #(= "Mini Author" (:by %)) mini-props))
        (is (true? (:isomorphic iso)) (pr-str iso))))))
