(ns kimun.rdf.turtle-test
  "Tests for `kimun.lib.rdf.turtle`: a golden of bytes for a fixed session that
   goes through every rule of `rules` (typed literals `#xsd`, `#lang`, `#inst`,
   a proposition as a term, `:replaces`, the four `:how`, a context with an
   `:iri`), determinism, `:lost`, the `:contexts` filter and the N-Quads
   reference."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.anchoring.interface.declared :as declared]
            [kimun.graph.interface.db :as db]
            [kimun.ports.interface.default :as host-default]
            [kimun.ports.interface.treesitter :as ts]
            [kimun.languages.interface.languages :as languages]
            [kimun.rdf.iri :as iri]
            [kimun.rdf.turtle :as t]
            [kimun.session.interface.session :as session]))

(def golden-path
  "The TriG the fixture session compiles to, byte for byte."
  "components/rdf/test/kimun/rdf/golden-session.trig")

(def ^:private src-ex
  "(ns vocab.ex {:iri \"http://example.org/ns#\"})

(relation knows \"A knows B.\")

(def-type Person {:kind :docstring :non-blank? true})

^{:by \"jp\"} (knows vocab.ex/alice bob)
(type-of vocab.ex/alice Person)
(let [p (knows bob carol)]
  (knows dave p))
")

(def ^:private src-people
  "(ns people)

(relation likes \"A likes B.\")

(likes alice \"tea \\\"hot\\\"\\nand sweet\")
(likes alice 3)
(likes alice #xsd/double \"2.5E0\")
(likes alice true)
(likes alice :st/draft)
(likes alice #xsd/date \"2026-11-30\")
(likes alice #lang/es \"té\")
(likes alice #inst \"2026-11-30T10:00:00Z\")
(likes (files \"src/**/*.cljc\") alice)
")

(defn fixture-db
  "The fixed session: two declared contexts (one with an `:iri`) plus the ops a
   reader, a model, kimun and a re-anchoring would add."
  []
  (let [s (session/open {:sources [{:file "kimun/ex.clj" :text src-ex}
                                   {:file "kimun/people.clj" :text src-people}]})
        d0 (:db (session/snapshot s))
        old-id (:id (first (db/q d0 {:r "people/likes" :b 3})))]
    (session/transact!
     s
     [{:op :def-relation :relation "seen-in" :doc "Entity seen in locator."}
      {:op :def-relation :relation "suggests" :doc "A suggests B."}
      {:op :def-relation :relation "parent" :doc "A has parent B."}
      {:op :def-relation :relation "odd" :doc "Odd assertion."}
      {:op :assert :r "people/likes" :a {:term "alice"} :b 4 :context "people" :by "jp"
       :replaces old-id :reason "she counted again" :at {:file "kimun/people.clj" :line 20}}
      {:op :assert :r "seen-in" :a {:term "bob"} :b {:anchor {:path "docs/a.md" :locator []}}
       :how :observed :by "reading docs/a.md:1" :fingerprint "abc123"}
      {:op :assert :r "suggests" :a {:term "carol"} :b {:term "dave"} :how :proposed
       :by "jev 0.3" :why "they co-occur" :context "people"}
      {:op :assert :r "parent" :a {:term "vocab.ex.child"} :b {:term "vocab.ex"} :how :calculated}
      {:op :assert :r "odd" :a "a literal" :b {:term "bob"}}])))

(deftest golden-bytes-of-the-fixture-session
  (let [d (fixture-db)
        out (t/compile-db d {:format :trig})]
    (is (= (slurp golden-path) (:text out)))
    (is (= :trig (:format out)))
    (is (= t/rules (:rules out)))
    (testing "every rule of the table is exercised by the golden"
      (let [text (:text out)]
        (doseq [needle ["rdf:type rdf:Property" "rdfs:comment" "rdf:type <urn:kimun:term:Person>"
                        "rdf:type rdfs:Class" "sh:NodeShape" "sh:targetClass"
                        "rdf:type rdf:Statement" "kimun:how kimun:declared"
                        "kimun:how kimun:observed" "kimun:how kimun:proposed" "kimun:how kimun:calculated"
                        "prov:wasAttributedTo <urn:kimun:agent:jp>" "rdfs:label \"jp\""
                        "prov:wasGeneratedBy <urn:kimun:activity:reading>" "prov:wasRevisionOf <urn:kimun:prop:"
                        ;; decision 24 onto PROV-O (2026-12-15): every :how has its activity
                        "prov:wasGeneratedBy <urn:kimun:activity:declare:kimun%2Fpeople.clj%3A20>"
                        "prov:wasGeneratedBy <urn:kimun:activity:propose:jev%200.3>"
                        "prov:wasGeneratedBy <urn:kimun:activity:calculate:kimun>"
                        "rdf:type prov:Activity" "rdf:type prov:Agent"
                        "kimun:at \"kimun/ex.clj:7\"" "kimun:why \"they co-occur\"" "kimun:fingerprint \"abc123\""
                        "kimun:reason \"she counted again\"" "kimun:context <urn:kimun:context:people>"
                        "\"2026-11-30\"^^xsd:date" "\"té\"@es" "\"2026-11-30T10:00:00Z\"^^xsd:dateTime"
                        "\"2.5E0\"^^xsd:double" "\"3\"^^xsd:integer" "\"true\"^^xsd:boolean"
                        "\"st/draft\"^^kimun:keyword" "\"tea \\\"hot\\\"\\nand sweet\""
                        "ex:knows <urn:kimun:prop:" "GRAPH <urn:kimun:context:vocab.ex> {"
                        "ex:alice" "<urn:kimun:ref:files%3Asrc%2F%2A%2A%2F%2A.cljc>"]]
          (is (str/includes? text needle) needle))))
    (testing "what has no rule is in :lost, never dropped"
      (is (= [{:what :proposition :id (:id (first (db/q d {:r "odd"})))
               :reason "its A \"a literal\" is a literal; an RDF subject is an IRI"}]
             (:lost out))))))

(deftest same-bytes-for-the-same-session
  (let [d (fixture-db)
        shuffled (update d :propositions (comp vec reverse))]
    (doseq [fmt [:trig :turtle]]
      (let [a (t/compile-db d {:format fmt})]
        (is (= (:text a) (:text (t/compile-db d {:format fmt}))))
        (is (= (:text a) (:text (t/compile-db (fixture-db) {:format fmt}))) "a fresh session")
        (is (= (:text a) (:text (t/compile-db shuffled {:format fmt}))) "the order of the propositions does not matter")))
    (is (= (:text (t/compile-nquads d {:format :trig})) (:text (t/compile-nquads shuffled {:format :trig}))))))

(deftest text-layout
  (let [text (:text (t/compile-db (fixture-db) {:format :trig}))
        lines (str/split-lines text)]
    (is (= ["@prefix ex: <http://example.org/ns#> ."
            "@prefix kimun: <urn:kimun:vocab:> ."
            "@prefix prov: <http://www.w3.org/ns/prov#> ."
            "@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> ."
            "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> ."
            "@prefix sh: <http://www.w3.org/ns/shacl#> ."
            "@prefix xsd: <http://www.w3.org/2001/XMLSchema#> ."]
           (take 7 lines)))
    (is (str/ends-with? text "}\n"))
    (is (not (str/includes? text "\r")))
    (testing "graphs in IRI order, the default graph first"
      (let [gs (keep #(second (re-matches #"GRAPH <([^>]+)> \{" %)) lines)]
        (is (= gs (sort gs)))
        (is (= ["urn:kimun:context:kimun.provenance" "urn:kimun:context:people" "urn:kimun:context:vocab.ex"] gs))
        (is (< (.indexOf ^String text "<urn:kimun:term:vocab.ex.child>")
               (.indexOf ^String text "GRAPH <")))))))

(deftest turtle-joins-the-graphs-and-says-so
  (let [d (fixture-db)
        ttl (t/compile-db d {:format :turtle})
        trig (t/compile-db d {:format :trig})]
    (is (not (str/includes? (:text ttl) "GRAPH")))
    (is (some #{t/separation-lost} (:lost ttl)))
    (is (= {:what :context-separation :id nil :reason "turtle no tiene grafos con nombre; usar TriG"} t/separation-lost))
    (is (not (some #{t/separation-lost} (:lost trig))))
    (is (= (:triples ttl) (:triples (t/compile-nquads d {:format :turtle}))))
    (is (= (:triples trig) (:triples (t/compile-nquads d {:format :trig}))))
    (testing "an empty session loses nothing"
      (let [one (t/compile-db (db/empty-db) {:format :turtle})]
        (is (= [] (:lost one)))
        (is (= 0 (:triples one)))))))

(deftest contexts-filter
  (let [d (fixture-db)
        out (t/compile-db d {:format :trig :contexts #{"people"}})]
    (is (str/includes? (:text out) "GRAPH <urn:kimun:context:people> {"))
    (is (not (str/includes? (:text out) "GRAPH <urn:kimun:context:vocab.ex> {")))
    (is (not (str/includes? (:text out) "<urn:kimun:term:vocab.ex.child>")) "the default graph is not kept")
    (is (= [] (:lost out)))))

(deftest nquads-reference
  (let [d (fixture-db)
        nq (t/compile-nquads d {:format :trig})
        lines (str/split-lines (:text nq))]
    (is (= lines (sort lines)))
    (is (= (count lines) (:triples nq) (count (distinct lines))))
    (is (every? #(str/ends-with? % " .") lines))
    (is (some #(= "<urn:kimun:term:vocab.ex.child> <urn:kimun:term:parent> <urn:kimun:term:vocab.ex> ." %) lines))
    (is (some #(str/ends-with? % "<urn:kimun:context:people> .") lines))
    (testing "with :turtle no line has a graph"
      (is (not-any? #(str/ends-with? % "<urn:kimun:context:kimun.provenance> .")
                    (str/split-lines (:text (t/compile-nquads d {:format :turtle})))))))
  (is (= "" (:text (t/compile-nquads (db/empty-db))))))

(deftest a-keyword-edit-policy-exports-as-an-odrl-policy
  ;; decision 35 onto the shipped vocab.odrl (2026-12-15)
  (let [d (assoc (db/empty-db) :projections
                 {"NoteDoc" {:name "NoteDoc" :context nil
                             :spec {:edit-policy {:decision :propose}}}})
        text (:text (t/compile-nquads d))]
    (is (str/includes? text "<urn:kimun:policy:NoteDoc> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/ns/odrl/2/Policy>"))
    (is (str/includes? text "<http://www.w3.org/ns/odrl/2/permission>"))
    (is (str/includes? text "<http://www.w3.org/ns/odrl/2/obtainConsent>"))))

(deftest rules-are-data
  (is (vector? t/rules))
  (is (every? #(and (keyword? (:id %)) (contains? % :from) (vector? (:to %)) (boolean? (:reversible %))) t/rules))
  (is (= #{:proposition :type-of :relation :def-type :reification :how :by :observed :replaces
           :at :anchor :notes :proposition-as-term :literal
           ;; decision 24 onto PROV-O (2026-12-15)
           :declared :calculated :proposed :agent}
         (set (map :id t/rules)))))

(deftest vocab-features-iri-typed-bnode-collection-and-no-provenance
  (let [d (db/transact (db/empty-db) kimun.ports.interface.default/host
                       [{:op :def-context :context "vocab.ex" :iri "http://example.org/ns#"}
                        {:op :def-relation :relation "prop" :doc "P." :kind :property :context "vocab.ex"}
                        {:op :assert :r "vocab.ex/prop" :a {:term "_0123456789abcdef0123"}
                         :b {:term "http://xmlns.com/foaf/0.1/Person" :iri true} :context "vocab.ex"}
                        {:op :assert :r "vocab.ex/prop" :a {:term "vocab.ex/Cls"}
                         :b {:literal "42" :datatype "http://qudt.org/schema/qudt/Quantity"} :context "vocab.ex"}
                        {:op :assert :r "vocab.ex/prop" :a {:term "vocab.ex/Cls"}
                         :b [{:term "vocab.ex/A"} "two" []] :context "vocab.ex"}])
        ttl (:text (t/compile-db d {:format :turtle :provenance? false :relation-meta? false}))
        nq (:text (t/compile-nquads d {:format :turtle :provenance? false :relation-meta? false}))]
    (is (not (str/includes? ttl "kimun:how")))
    (is (not (str/includes? ttl "rdf:Statement")))
    (is (not (str/includes? ttl "rdf:Property")))
    (is (str/includes? ttl "_:b0123456789abcdef0123"))
    (is (str/includes? ttl "<http://xmlns.com/foaf/0.1/Person>"))
    (is (str/includes? ttl "\"42\"^^<http://qudt.org/schema/qudt/Quantity>"))
    (is (str/includes? ttl "rdf:first"))
    (is (str/includes? ttl "rdf:rest rdf:nil"))
    (is (str/includes? nq "_:b0123456789abcdef0123 <http://example.org/ns#prop> <http://xmlns.com/foaf/0.1/Person> ."))))

(deftest session-records-the-iri-of-a-context
  (is (= "http://example.org/ns#" (get-in (db/contexts (fixture-db)) ["vocab.ex" :iri])))
  (is (= {} (db/contexts (db/empty-db)))))

(deftest deterministic-prefix-disambiguation-on-collisions
  (testing "disambiguate-prefixes assigns p, p_2 canonically regardless of order and protects base prefixes"
    (let [contexts-a [{:context "desk.onto" :iri "https://b.example.org/onto#"}
                      {:context "alpha.onto" :iri "https://a.example.org/onto#"}
                      {:context "app.rdf" :iri "https://custom.example.org/rdf#"}]
          contexts-b (vec (reverse contexts-a))
          m-a (iri/disambiguate-prefixes iri/namespaces contexts-a)
          m-b (iri/disambiguate-prefixes iri/namespaces contexts-b)]
      (is (= m-a m-b))
      (is (= "https://a.example.org/onto#" (get m-a "onto")))
      (is (= "https://b.example.org/onto#" (get m-a "onto_2")))
      (is (= "http://www.w3.org/1999/02/22-rdf-syntax-ns#" (get m-a "rdf")))
      (is (= "https://custom.example.org/rdf#" (get m-a "rdf_2")))))

  (testing "Turtle export disambiguates colliding context prefixes deterministically independent of tx order"
    (let [txs-1 [{:op :def-context :context "beta.onto" :iri "https://beta.example.org/ns#"}
                 {:op :def-context :context "alpha.onto" :iri "https://alpha.example.org/ns#"}
                 {:op :def-relation :relation "beta.onto/rel" :doc "Beta"}
                 {:op :def-relation :relation "alpha.onto/rel" :doc "Alpha"}
                 {:op :assert :r "alpha.onto/rel" :a {:term "alpha.onto/A"} :b {:term "beta.onto/B"} :context "alpha.onto"}]
          txs-2 (vec (concat (reverse (take 2 txs-1)) (drop 2 txs-1)))
          db-1 (db/transact (db/empty-db) host-default/host txs-1)
          db-2 (db/transact (db/empty-db) host-default/host txs-2)
          out-1 (:text (t/compile-db db-1 {:format :turtle}))
          out-2 (:text (t/compile-db db-2 {:format :turtle}))]
      (is (= out-1 out-2))
      (is (str/includes? out-1 "@prefix onto: <https://alpha.example.org/ns#> ."))
      (is (str/includes? out-1 "@prefix onto_2: <https://beta.example.org/ns#> ."))
      (is (str/includes? out-1 "onto:A"))
      (is (str/includes? out-1 "onto_2:B")))))

;; ------------------------------------------------ Web Annotation of anchors

(def ^:private anchored-src
  "(ns notes)

(relation about \"A is about B.\")

(about notes/x (at \"docs/a.md\" [\"Intro\"]))
(about notes/y (at \"docs/gone.md\" [\"Gone\"]))
(about notes/z (at \"docs/a.md\"))
")

(def ^:private a-md
  "# Intro\n\nHello world.\n\n# Other\n\nMore.\n")

(defn- anchored-db
  "A session whose propositions anchor a section, a section of a missing file
   and a whole file."
  []
  (:db (session/snapshot (session/open {:sources [{:file "kimun/notes.clj" :text anchored-src}]}))))

(defn- resolution
  "`t/resolved-anchors` of the anchors of `d` over the files `texts`."
  [d texts]
  (t/resolved-anchors (declared/states host-default/host (:propositions d)
                                       {:read-now #(get texts %) :languages languages/default})
                      texts))

(deftest anchors-are-web-annotation-specific-resources
  (let [d (anchored-db)
        texts {"docs/a.md" a-md}
        res (resolution d texts)
        sec "at:docs/a.md#[[\"Intro\"]]"
        gone "at:docs/gone.md#[[\"Gone\"]]"]
    (testing "the resolution gives the full text of the anchor and its line range"
      (is (= {sec {:lines [0 3] :exact "# Intro\n\nHello world.\n"}} res)
          "the missing file and the whole-file anchor have no range"))
    (testing "each anchor of a part of a file is an oa:SpecificResource with its file as oa:hasSource"
      (let [out (t/compile-db d {:format :trig :anchors res})
            text (:text out)
            nq (:text (t/compile-nquads d {:format :trig :anchors res}))
            A (fn [r] (str "<" (iri/ref-iri r) ">"))]
        (is (str/includes? text "@prefix oa: <http://www.w3.org/ns/oa#> ."))
        (is (str/includes? text "@prefix dcterms: <http://purl.org/dc/terms/> ."))
        (doseq [r [sec gone]]
          (is (str/includes? nq (str (A r) " <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/ns/oa#SpecificResource>")) r))
        (is (str/includes? nq (str (A sec) " <http://www.w3.org/ns/oa#hasSource> " (A "at:docs/a.md"))))
        (is (str/includes? nq (str (A gone) " <http://www.w3.org/ns/oa#hasSource> " (A "at:docs/gone.md"))))
        (is (not (str/includes? nq (str (A "at:docs/a.md") " <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/ns/oa#SpecificResource>")))
            "a whole-file anchor is the source itself")
        (testing "the resolved one carries a TextQuoteSelector and an RFC 5147 FragmentSelector"
          (is (str/includes? text "oa:exact \"# Intro\\n\\nHello world.\\n\""))
          (is (str/includes? text "rdf:type oa:TextQuoteSelector"))
          (is (str/includes? text "rdf:type oa:FragmentSelector"))
          (is (str/includes? text "rdf:value \"line=0,3\""))
          (is (str/includes? text "dcterms:conformsTo <http://tools.ietf.org/rfc/rfc5147>"))
          (is (= 2 (count (re-seq #"<http://www.w3.org/ns/oa#hasSelector>" nq))) "only the resolved anchor has selectors"))
        (testing "the unresolved one is said in :lost"
          (is (= [{:what :anchor-selector :id gone}]
                 (mapv #(select-keys % [:what :id]) (filter #(= :anchor-selector (:what %)) (:lost out))))))
        (testing "deterministic"
          (is (= text (:text (t/compile-db (update d :propositions (comp vec reverse)) {:format :trig :anchors res})))))))
    (testing "without a resolution only oa:hasSource is projected and nothing is reported"
      (let [out (t/compile-db d {:format :trig})]
        (is (str/includes? (:text out) "oa:hasSource"))
        (is (not (str/includes? (:text out) "oa:hasSelector")))
        (is (empty? (filter #(= :anchor-selector (:what %)) (:lost out))))))))

(deftest a-recursive-anchor-exports-the-innermost-text-and-file-lines
  (if-not (ts/available?)
    (println "SKIPPED (no tree-sitter pod): a-recursive-anchor-exports-the-innermost-text-and-file-lines")
    (let [src "(ns notes)\n\n(relation about \"A is about B.\")\n\n(about notes/w (at \"docs/b.md\" [\"Code\"] {:type :code :n 1} {:in :python} {:symbol \"f\"}))\n"
          d (:db (session/snapshot (session/open {:sources [{:file "kimun/notes.clj" :text src}]})))
          b-md "# Code\n\n```python\nimport os\n\ndef f(x):\n    return x\n```\n"
          res (resolution d {"docs/b.md" b-md})
          [[r v]] (seq res)]
      (testing "the resolution: lines of the file, the exact text of the innermost part"
        (is (= {:lines [5 7] :exact "def f(x):\n    return x"} v))
        (is (str/includes? r "{:in :python}")))
      (testing "the selectors of the export"
        (let [text (:text (t/compile-db d {:format :trig :anchors res}))]
          (is (str/includes? text "oa:exact \"def f(x):\\n    return x\""))
          (is (str/includes? text "rdf:value \"line=5,7\"")))))))

;; ---------------------------------------- Web Annotation of code anchors
;; `docs/v2/17-estandares.md` §3: a code symbol anchored with `(at path {:symbol
;; "Foo.bar"})` is projected with the same rule as a Markdown section.

(def ^:private code-src
  "(ns notes)

(relation uses \"A uses B.\")

(uses (at \"mod.py\" {:symbol \"Foo.bar\"}) foo-bar)
")

(def ^:private code-py
  "class Foo:\n    \"\"\"A foo.\"\"\"\n\n    def bar(self, x):\n        \"\"\"Return x.\"\"\"\n        return x\n")

(defmacro ^:private with-pod
  "Runs `body` only when the pod parses `grammar`; otherwise says it skipped."
  [name grammar & body]
  `(if (and (ts/available?)
            (try (ts/parse-lang "" ~grammar) true (catch Exception _# false)))
     (do ~@body)
     (println (str "SKIPPED (no tree-sitter pod with " ~grammar "): " ~name))))

(deftest code-anchors-are-web-annotation-specific-resources
  (with-pod "code-anchors-web-annotation" "python"
    (let [d (:db (session/snapshot (session/open {:sources [{:file "kimun/notes.clj" :text code-src}]})))
          texts {"mod.py" code-py}
          res (resolution d texts)
          [ref r] (first res)
          out (t/compile-db d {:format :trig :anchors res})
          text (:text out)
          nq (:text (t/compile-nquads d {:format :trig :anchors res}))
          A (fn [x] (str "<" (iri/ref-iri x) ">"))]
      (testing "the code adapter resolves the symbol to its lines and exact text"
        (is (= 1 (count res)))
        (is (= {:lines [3 6]
                :exact "    def bar(self, x):\n        \"\"\"Return x.\"\"\"\n        return x\n"}
               r)))
      (testing "it is an oa:SpecificResource of its file, like a Markdown section"
        (is (str/includes? nq (str (A ref) " <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/ns/oa#SpecificResource>")))
        (is (str/includes? nq (str (A ref) " <http://www.w3.org/ns/oa#hasSource> " (A "at:mod.py"))))
        (is (str/includes? text "rdf:type oa:TextQuoteSelector"))
        (is (str/includes? text "rdf:type oa:FragmentSelector"))
        (is (str/includes? text "rdf:value \"line=3,6\""))
        (is (str/includes? text "dcterms:conformsTo <http://tools.ietf.org/rfc/rfc5147>"))
        (is (empty? (filter #(= :anchor-selector (:what %)) (:lost out)))))
      (testing "deterministic and nothing lost"
        (is (= text (:text (t/compile-db (update d :propositions (comp vec reverse)) {:format :trig :anchors res}))))))))
