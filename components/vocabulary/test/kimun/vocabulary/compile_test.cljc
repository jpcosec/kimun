(ns kimun.vocabulary.compile-test
  "Tests of `kimun.vocabulary.core` over a temp project: `compile!` (Turtle → `vocab.<p>`) and
   `check-all` (fresh sha256 → :ok, edited source → :stale, declared/missing prefixes)."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.vocabulary.core :as vocab]
            [kimun.test-util.interface :as ktu]))

(def ^:private ttl
  (str "@prefix demo: <http://ex.org/demo#> .\n"
       "@prefix owl: <http://www.w3.org/2002/07/owl#> .\n"
       "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n"
       "demo:Widget a owl:Class ; rdfs:label \"Widget\"@en .\n"
       "demo:partOf a owl:ObjectProperty .\n"))

(defn- project!
  "A temp project with a manifest (`:demo` compiled, `:hand` declared by hand) and the Turtle
   source of `:demo`."
  []
  (let [root (str (ktu/temp-dir "kimun-vocab-"))]
    (fs/create-dirs (fs/path root "resources" "kimun" "vocab"))
    (fs/create-dirs (fs/path root "vocab"))
    (spit (str (fs/path root "resources/kimun/vocab/sources.edn"))
          (str "{:demo {:iri \"http://ex.org/demo#\" :author \"t\" :url \"http://ex.org/demo\"}\n"
               " :hand {:iri \"http://ex.org/hand#\" :declared true}}"))
    (spit (str (fs/path root "vocab" "demo.ttl")) ttl)
    root))

(defn- err-type [thunk]
  (try (thunk) nil (catch clojure.lang.ExceptionInfo e (:type (ex-data e)))))

(deftest compile-writes-the-context-and-check-finds-it-fresh
  (let [root (project!)]
    (testing "compile! answers what it compiled and writes vocab/demo.clj"
      (let [c (vocab/compile! ["vocab/demo.ttl"] {:prefix "demo"} {:cwd root})]
        (is (= "demo" (:prefix c)))
        (is (= "vocab.demo" (:ns c)))
        (is (= "http://ex.org/demo#" (:iri c)))
        (is (= "vocab/demo.ttl" (:source c)))
        (is (= "resources/kimun/vocab/demo.clj" (:out c)))
        (is (fs/regular-file? (fs/path root (:out c))))
        (is (= 1 (:relations c)))
        (is (map? (:lost-summary c)))))
    (testing "check-all sees it fresh and isomorphic"
      (let [{:keys [results stale mismatches]} (vocab/check-all [] {} {:cwd root})]
        (is (= 1 (count results)))
        (is (= :ok (:status (first results))))
        (is (empty? stale))
        (is (empty? mismatches))))))

(deftest an-edited-source-is-stale
  (let [root (project!)]
    (vocab/compile! ["vocab/demo.ttl"] {:prefix "demo"} {:cwd root})
    (spit (str (fs/path root "vocab" "demo.ttl"))
          (str "@prefix demo: <http://ex.org/demo#> .\n"
               "demo:Widget a <http://www.w3.org/2002/07/owl#Class> .\n"))
    (let [{:keys [results stale]} (vocab/check-all [] {} {:cwd root})]
      (is (= :stale (:status (first results))))
      (is (= ["demo"] (mapv :prefix stale))))))

(deftest compile-rejects-bad-inputs
  (let [root (project!)]
    (is (= :vocab/missing
           (err-type #(vocab/compile! ["vocab/nope.ttl"] {:prefix "demo"} {:cwd root}))))
    (is (= :cli/usage (err-type #(vocab/compile! ["vocab/demo.ttl"] {} {:cwd root})))
        "--prefix is required")
    (is (= :vocab/declared
           (err-type #(vocab/compile! ["vocab/demo.ttl"] {:prefix "hand"} {:cwd root}))))
    (is (= :cli/usage
           (err-type #(vocab/compile! ["vocab/demo.ttl"] {:prefix "demo" :rdf-format "json"}
                                       {:cwd root}))))))

(deftest check-rejects-declared-and-missing-vocabularies
  (let [root (project!)]
    (is (= :vocab/declared (err-type #(vocab/check-all ["hand"] {} {:cwd root}))))
    (testing "a project with no compiled vocabularies is :vocab/missing"
      (is (= :vocab/missing
             (err-type #(vocab/check-all [] {} {:cwd (str (ktu/temp-dir "kimun-empty-"))})))))
    (testing "a compiled file that the manifest does not register is called out"
      (vocab/compile! ["vocab/demo.ttl"] {:prefix "demo"} {:cwd root})
      (let [other (str (ktu/temp-dir "kimun-unreg-"))]
        (fs/create-dirs (fs/path other "resources" "kimun" "vocab"))
        (spit (str (fs/path other "resources" "kimun" "vocab" "sources.edn")) "{}")
        (spit (str (fs/path other "resources" "kimun" "vocab" "x.clj")) "(ns vocab.x)\n")
        (let [e (try (vocab/check-all [] {} {:cwd other})
                     (catch clojure.lang.ExceptionInfo ex ex))]
          (is (= :vocab/missing (:type (ex-data e))))
          (is (str/includes? (ex-message e) "not registered")))))))
