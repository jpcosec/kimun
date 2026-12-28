(ns kimun.cli.sdk.rdf-test
  "The SDK operations of the RDF projection over a sample project:
   `export-rdf` (read-only, deterministic, `:contexts`), `export-rdf-check`
   (isomorphism through the semantic adapter, with the keys the task fixes) and
   `semantic-health`. The adapter-backed ones skip as
   `kimun.semantic-engine.process-test/available?` says."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.service.sdk :as service-sdk]
            [kimun.session-command.interface :as plugin]
            [kimun.semantic-engine.process-test :as pt]
            [kimun.test-util.interface :as tu]))

(def ^:private test-sdk
  "The SDK of the sessions under test."
  service-sdk/fns)

(defn- sample-project
  "A project with two declaration files, one of them a context with an `:iri`."
  []
  (let [dir (tu/temp-dir "kimun-rdf-sdk-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (spit (str (fs/path dir "kimun" "ex.clj"))
          (str "(ns vocab.ex {:iri \"http://example.org/ns#\"})\n"
               "(relation knows \"A knows B.\")\n"
               "^{:by \"jp\"} (knows vocab.ex/alice bob)\n"
               "(knows bob #xsd/date \"2026-11-30\")\n"))
    (spit (str (fs/path dir "kimun" "people.clj"))
          (str "(ns people)\n"
               "(relation likes \"A likes B.\")\n"
               "(likes alice #lang/es \"té\")\n"))
    dir))

(defn- value
  "The value of evaluating `code` in the project at `dir`."
  [dir code]
  (let [res (plugin/eval-command [code] {:sdk test-sdk :memory true} {:cwd (str dir)})]
    (is (true? (:ok res)) (pr-str res))
    (get-in res [:data :value])))

(deftest export-rdf-is-read-only-and-deterministic
  (let [dir (sample-project)
        a (value dir "(export-rdf {:format :trig})")
        b (value dir "(export-rdf {:format :trig})")
        ttl (value dir "(export-rdf)")
        one (value dir "(export-rdf {:format \"trig\" :contexts [\"people\"]})")]
    (is (= #{:format :text :triples :lost :lines-counted} (set (keys a))))
    (is (= (:text a) (:text b)))
    (is (= :trig (keyword (name (:format a)))))
    (is (str/includes? (:text a) "@prefix ex: <http://example.org/ns#> ."))
    (is (str/includes? (:text a) "ex:alice"))
    (is (str/includes? (:text a) "GRAPH <urn:kimun:context:vocab.ex> {"))
    (is (= :turtle (keyword (name (:format ttl)))))
    (testing "what has no rule is explained: the base plugins and commands of the session, and the joined graphs"
      (let [lost (mapv #(update % :what (comp keyword name)) (:lost ttl))]
        (is (= #{:plugin :command :context-separation} (set (map :what lost))))
        (is (some #{{:what :context-separation :id nil :reason "turtle no tiene grafos con nombre; usar TriG"}} lost))
        (is (= (set (remove #(= :context-separation (:what %)) lost))
               (set (map #(update % :what (comp keyword name)) (:lost a)))))))
    (is (not (str/includes? (:text one) "vocab.ex> {")))
    (is (str/includes? (:text one) "\"té\"@es"))))

(deftest export-rdf-check-and-health
  (when (pt/available?)
    (let [dir (sample-project)
          r (value dir "(export-rdf-check {:format :trig})")
          r2 (value dir "(export-rdf-check)")
          h (value dir "(semantic-health)")]
      (is (= #{:isomorphic :triples :only-turtle :only-reference :lost} (set (keys r))))
      (is (true? (:isomorphic r)))
      (is (pos? (:triples r)))
      (is (= [] (:only-turtle r) (:only-reference r)))
      (is (every? #(#{"plugin" "command"} (name (:what %))) (:lost r)))
      (is (true? (:isomorphic r2)))
      (is (= 1 (- (count (:lost r2)) (count (:lost r)))) "Turtle says it joined the graphs")
      (is (= "7.6.0" (:rdflib h))))))

(deftest export-rdf-carries-the-web-annotation-selectors-of-anchors
  (let [dir (sample-project)]
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "docs" "a.md")) "# Intro\n\nHello world.\n\n# Other\n\nMore.\n")
    (spit (str (fs/path dir "kimun" "notes.clj"))
          (str "(ns notes)\n"
               "(relation about \"A is about B.\")\n"
               "(about notes/x (at \"docs/a.md\" [\"Intro\"] {:type :paragraph :n 1}))\n"
               "(about notes/y (at \"docs/gone.md\" [\"Gone\"]))\n"))
    (let [out (value dir "(export-rdf {:format :trig})")
          text (:text out)]
      (testing "a block anchor that resolves carries both selectors"
        (is (str/includes? text "rdf:type oa:SpecificResource"))
        (is (str/includes? text "rdf:type oa:TextQuoteSelector"))
        (is (str/includes? text "oa:exact \"Hello world.\\n\""))
        (is (str/includes? text "rdf:type oa:FragmentSelector"))
        (is (str/includes? text "rdf:value \"line=2,3\""))
        (is (str/includes? text "dcterms:conformsTo <http://tools.ietf.org/rfc/rfc5147>")))
      (testing "an anchor into a missing file has only oa:hasSource and is listed in :lost"
        (is (str/includes? text "<urn:kimun:ref:at%3Adocs%2Fgone.md>"))
        (is (= ["at:docs/gone.md#[[\"Gone\"]]"]
               (mapv :id (filter #(= "anchor-selector" (name (:what %))) (:lost out)))))))))
