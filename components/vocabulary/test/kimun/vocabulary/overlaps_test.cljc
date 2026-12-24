(ns kimun.vocabulary.overlaps-test
  "Unit tests for `kimun.vocabulary.overlaps`: normalization, small fixture
   vocabularies overlap grouping with asserted links, and live bundled scan."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.vocabulary.overlaps :as overlaps]
            [kimun.test-util.interface :as ktu]))

(deftest normalize-key-rules
  (is (= "title" (overlaps/normalize-key "Title")))
  (is (= "datecreated" (overlaps/normalize-key "Date Created")))
  (is (= "organizacion" (overlaps/normalize-key "Organización")))
  (is (= "foobar" (overlaps/normalize-key "foo-bar_!")))
  (is (nil? (overlaps/normalize-key "---"))))

(deftest overlaps-on-two-small-fixture-vocabs
  (let [dir (ktu/temp-dir "kimun-overlaps-")]
    (spit (str (fs/path dir "alpha.clj"))
          "(ns vocab.alpha {:iri \"https://example.org/alpha#\"})\n(relation creator \"Creator.\" {:kind :object})\n(rdfs/label vocab.alpha/creator #lang/en \"Creator\")\n(rdf/type vocab.alpha/Person rdfs/Class)\n(rdfs/label vocab.alpha/Person \"Person\")\n")
    (spit (str (fs/path dir "beta.clj"))
          "(ns vocab.beta {:iri \"https://example.org/beta#\"}\n  (:require [vocab.alpha :as alpha]\n            [vocab.owl :as owl]))\n(relation creator \"Beta creator.\" {:kind :object})\n(skos/prefLabel vocab.beta/creator #lang/en \"Creator\")\n(owl/equivalentProperty vocab.beta/creator alpha/creator)\n(rdf/type vocab.beta/Person owl/Class)\n")
    (spit (str (fs/path dir "sources.edn"))
          "{:alpha {:iri \"https://example.org/alpha#\"} :beta {:iri \"https://example.org/beta#\"}}")
    (let [groups (overlaps/compute-overlaps {:vocab-dir (str dir)})
          by-k (into {} (map (juxt :key identity)) groups)]
      (is (= ["creator" "person"] (mapv :key groups)))
      (is (= 2 (count (get-in by-k ["creator" :terms]))))
      (is (= [["vocab.beta/creator" "vocab.owl/equivalentProperty" "vocab.alpha/creator"]]
             (get-in by-k ["creator" :asserted])))
      (is (= [] (get-in by-k ["person" :asserted]))))))

(deftest overlaps-across-real-bundled-vocabularies
  (let [groups (overlaps/compute-overlaps {:prefixes ["dc" "dcterms" "schema"]})
        by-k (into {} (map (juxt :key identity)) groups)]
    (is (contains? by-k "creator"))
    (is (contains? by-k "title"))
    (is (some #(= ["vocab.schema/creator" "vocab.owl/equivalentProperty" "vocab.dcterms/creator"] %)
              (get-in by-k ["creator" :asserted])))))
