(ns kimun.cli.vocab-commands-test
  "Direct tests of the `kimun vocab` command namespace (`kimun.face.cli.commands.vocab`): the
   envelopes of `compile` and `check` (ok, stale exit 2, roundtrip mismatch exit 3) and the
   dispatch of subcommands. Compiling and checking need the semantic adapter."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.cli.commands.vocab :as cmd]
            [kimun.rdf.interface.engine :as engine]
            [kimun.rdf.interface.process :as process]
            [kimun.test-util.interface :as ktu]))

(def ^:private ttl
  (str "@prefix ex: <urn:kimun:test:mini:> .\n"
       "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
       "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
       "ex:Mini a owl:Class ; rdfs:label \"Mini\" .\n"
       "ex:partOf a owl:ObjectProperty ; rdfs:label \"part of\" .\n"))

(def ^:private manifest
  "{:mini {:iri \"urn:kimun:test:mini:\" :format :turtle :url \"https://example.invalid/mini\"}}\n")

(defn- adapter? []
  (try (engine/health (process/engine)) true (catch Exception _ false)))

(defn- project!
  []
  (let [dir (ktu/temp-dir "kimun-vocab-cmd-")]
    (doseq [[rel text] [["resources/kimun/vocab/sources.edn" manifest]
                        ["resources/kimun/vocab/sources/mini.ttl" ttl]]]
      (let [f (fs/path dir rel)]
        (fs/create-dirs (fs/parent f))
        (spit (str f) text)))
    (doseq [v ["rdf" "rdfs" "owl"]]
      (fs/copy (fs/path "resources/kimun/vocab" (str v ".clj"))
               (fs/path dir "resources/kimun/vocab" (str v ".clj"))))
    dir))

(defn- ctx [dir] {:cwd dir :env {}})
(defn- err-of [f] (try (f) nil (catch Exception e (:type (ex-data e)))))

(deftest dispatch-routes-and-refuses-unknown-subcommands
  (let [ctx (ctx (ktu/temp-dir "kimun-vocab-cmd-empty-"))]
    (testing "unknown subcommand names the known ones and exits 6"
      (let [e (cmd/dispatch "nope" [] {} ctx)]
        (is (false? (:ok e)))
        (is (= 6 (:exit e)))
        (is (= ["check" "compile"] (get-in e [:error :data :known])))
        (is (str/includes? (get-in e [:error :message]) "unknown subcommand `vocab nope`"))))
    (testing "no subcommand says one is missing"
      (let [e (cmd/dispatch nil [] {} ctx)]
        (is (= 6 (:exit e)))
        (is (str/includes? (get-in e [:error :message]) "missing subcommand"))))
    (testing "a source that does not exist surfaces the ops error"
      (is (= :vocab/missing (err-of #(cmd/dispatch "compile" ["nope.ttl"] {:prefix "mini"} ctx)))))))

(deftest compile-and-check-envelopes
  (if-not (adapter?)
    (println "SKIPPED (no semantic adapter): compile-and-check-envelopes")
    (let [dir (project!)
          c (ctx dir)
          src "resources/kimun/vocab/sources/mini.ttl"]
      (testing "compile answers its own envelope with what it wrote"
        (let [e (cmd/dispatch "compile" [src] {:prefix "mini"} c)]
          (is (true? (:ok e)))
          (is (= "vocab compile" (:command e)))
          (is (= "vocab.mini" (get-in e [:data :ns])))
          (is (= "resources/kimun/vocab/mini.clj" (get-in e [:data :out])))))
      (testing "check of a fresh, isomorphic one is ok"
        (let [e (cmd/dispatch "check" ["mini"] {} c)]
          (is (true? (:ok e)))
          (is (= "vocab check" (:command e)))
          (is (= 1 (get-in e [:data :checked])))
          (is (= 0 (get-in e [:data :stale])))
          (is (= 0 (get-in e [:data :mismatches])))
          (is (= :ok (get-in e [:data :results 0 :status])))))
      (testing "a compiled context that does not round trip to its source is a mismatch, exit 3"
        (let [out (str (fs/path dir "resources/kimun/vocab/mini.clj"))
              original (slurp out)]
          (is (str/includes? original "(rdfs/label vocab.mini/Mini \"Mini\")") "the compiled context states the label")
          (spit out (str/replace original "(rdfs/label vocab.mini/Mini \"Mini\")"
                                  "(rdfs/label vocab.mini/Mini \"Mini inventada\")"))
          (let [e (cmd/dispatch "check" ["mini"] {} c)]
            (is (false? (:ok e)))
            (is (= "vocab/roundtrip-mismatch" (get-in e [:error :type])))
            (is (= 3 (:exit e)))
            (is (= ["mini"] (get-in e [:error :data :mismatches])))
            (is (str/includes? (get-in e [:error :message]) "roundtrip")))
          (spit out original)))
      (testing "a source changed after compiling is stale, exit 2"
        (spit (str (fs/path dir "resources/kimun/vocab/sources/mini.ttl")) (str ttl "ex:More a owl:Class .\n"))
        (let [e (cmd/dispatch "check" ["mini"] {} c)]
          (is (false? (:ok e)))
          (is (= "vocab/stale" (get-in e [:error :type])))
          (is (= 2 (:exit e)))
          (is (= ["mini"] (get-in e [:error :data :stale]))))))))
