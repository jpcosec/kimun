(ns kimun.vocabulary.core-test
  "Direct tests of `kimun.vocabulary.core`: compiling a Turtle source into a deterministic `vocab.<p>`
   context, the checks of a compiled one (source sha freshness, roundtrip isomorphism) and the
   usage / declared / missing errors. The roundtrip needs the semantic adapter (python)."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.rdf.interface.engine :as engine]
            [kimun.rdf.interface.process :as process]
            [kimun.vocabulary.core :as vocab]
            [kimun.test-util.interface :as ktu]))

(def ^:private ttl
  (str "@prefix ex: <urn:kimun:test:mini:> .\n"
       "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
       "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
       "ex:Mini a owl:Class ; rdfs:label \"Mini\" .\n"
       "ex:partOf a owl:ObjectProperty ; rdfs:label \"part of\" .\n"))

(def ^:private manifest
  (str "{:mini {:file \"resources/kimun/vocab/sources/mini.ttl\"\n"
       "        :iri \"urn:kimun:test:mini:\" :url \"https://example.invalid/mini\"\n"
       "        :format :turtle :author \"test\"}\n"
       " :hand {:declared true :iri \"urn:kimun:test:hand:\"}}\n"))

(defn- project!
  "A temp project with the sources manifest, the `mini` Turtle source and the compiled
   vocabularies it leans on (`rdf`, `rdfs`, `owl`), so the compiler knows their terms."
  []
  (let [dir (ktu/temp-dir "kimun-ops-vocab-")]
    (doseq [[rel text] [["resources/kimun/vocab/sources.edn" manifest]
                        ["resources/kimun/vocab/sources/mini.ttl" ttl]]]
      (let [f (fs/path dir rel)]
        (fs/create-dirs (fs/parent f))
        (spit (str f) text)))
    (doseq [v ["rdf" "rdfs" "owl"]]
      (fs/copy (fs/path "resources/kimun/vocab" (str v ".clj"))
               (fs/path dir "resources/kimun/vocab" (str v ".clj"))))
    dir))

(defn- err-of [f]
  (try (f) nil (catch Exception e (or (:type (ex-data e)) (ex-message e)))))

(defn- adapter? []
  (try (engine/health (process/engine)) true (catch Exception _ false)))

(deftest usage-declared-and-missing-are-errors
  (let [dir (project!)]
    (is (= :vocab/missing (err-of #(vocab/compile! ["nope.ttl"] {:prefix "mini"} {:cwd dir}))))
    (is (= :cli/usage (err-of #(vocab/compile! ["resources/kimun/vocab/sources/mini.ttl"] {} {:cwd dir}))))
    (is (= :vocab/declared (err-of #(vocab/compile! ["resources/kimun/vocab/sources/mini.ttl"]
                                                    {:prefix "hand"} {:cwd dir}))))
    (is (= :vocab/declared (err-of #(vocab/check-all ["hand"] {} {:cwd dir}))))
    (is (= :vocab/missing (err-of #(vocab/check-all [] {} {:cwd (ktu/temp-dir "kimun-ops-empty-")}))))))

(deftest compiling-a-source-is-deterministic-and-check-all-reads-it
  (if-not (adapter?)
    (println "SKIPPED (no semantic adapter): compiling-a-source-is-deterministic-and-check-all-reads-it")
    (let [dir (project!)]
      (testing "compile writes the context and reports what it kept and lost"
        (let [r (vocab/compile! ["resources/kimun/vocab/sources/mini.ttl"] {:prefix "mini"} {:cwd dir})]
          (is (= "mini" (:prefix r)))
          (is (= "vocab.mini" (:ns r)))
          (is (= "urn:kimun:test:mini:" (:iri r)))
          (is (= "resources/kimun/vocab/mini.clj" (:out r)))
          (is (fs/regular-file? (fs/path dir "resources/kimun/vocab/mini.clj")))
          (is (pos? (:propositions r)))
          (is (= 1 (:relations r)))
          (is (empty? (:lost-summary r))
              "rdf, rdfs and owl are compiled in the project: nothing of the source is lost"))
      (testing "compiling twice gives the same bytes"
        (let [sha1 (:out-sha256 (vocab/compile! ["resources/kimun/vocab/sources/mini.ttl"] {:prefix "mini"} {:cwd dir}))
              sha2 (:out-sha256 (vocab/compile! ["resources/kimun/vocab/sources/mini.ttl"] {:prefix "mini"} {:cwd dir}))]
          (is (= sha1 sha2))))
      (testing "check-all: fresh and isomorphic is ok"
        (let [{:keys [results stale mismatches]} (vocab/check-all ["mini"] {} {:cwd dir})]
          (is (= 1 (count results)))
          (is (= :ok (:status (first results))))
          (is (empty? stale))
          (is (empty? mismatches))
          (is (true? (:isomorphic-without-lost (first results))))))
      (testing "a source that changed after compiling is stale"
        (spit (str (fs/path dir "resources/kimun/vocab/sources/mini.ttl"))
              (str ttl "ex:other a owl:Class .\n"))
        (let [{:keys [results stale]} (vocab/check-all ["mini"] {} {:cwd dir})]
          (is (= ["mini"] (mapv :prefix stale)) "the compiled source sha no longer matches the file")
          (is (= :stale (:status (first results))))))
      (testing "a hand-declared vocabulary is skipped when checking them all"
        (spit (str (fs/path dir "resources/kimun/vocab/hand.clj")) "(ns vocab.hand)\n")
        (let [{:keys [results]} (vocab/check-all [] {} {:cwd dir})]
          (is (= ["mini"] (mapv :prefix results))))))))
)