(ns kimun.face.cli.vocab-test
  "CLI and on-demand `:require` loading tests for `kimun vocab compile` and
   `kimun vocab check`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.face.cli.main :as main]
            [kimun.graph.interface.db :as db]
            [kimun.declare.interface.declare :as declare]
            [kimun.rdf.interface.engine :as engine]
            [kimun.rdf.interface.process :as process]
            [kimun.session.interface.session :as session]
            [kimun.test-util :as ktu]))

(defn- available? []
  (try (engine/health (process/engine)) true
       (catch clojure.lang.ExceptionInfo e
         (when (System/getenv "CI") (throw e))
         false)))

(defn- run-cli [cwd & argv]
  (:envelope (main/run (vec argv) {"USER" "tester"} (str cwd))))

(deftest vocab-compile-check-and-stale-detection
  (when (available?)
    (let [dir (ktu/temp-dir "kimun-vocab-cli-")
          mini-dst (fs/path dir "sources" "mini.ttl")]
      (fs/create-dirs (fs/path dir "sources"))
      (spit (str mini-dst) (slurp "test/fixtures/vocab/mini.ttl"))
      ;; Provide minimal rdf/rdfs/owl compiled stubs in output dir so external predicates resolve.
      (let [res (run-cli dir "vocab" "compile" "sources/mini.ttl"
                         "--prefix" "mini"
                         "--iri" "http://example.org/mini#"
                         "--author" "Mini Tester"
                         "--out" "resources/kimun/vocab/mini.clj")
            out-file (fs/path dir "resources/kimun/vocab/mini.clj")]
        (is (true? (:ok res)) (pr-str res))
        (is (fs/regular-file? out-file))
        (let [chk (run-cli dir "vocab" "check" "mini")]
          (is (true? (:ok chk)) (pr-str chk))
          (is (= 1 (get-in chk [:data :checked])))
          (is (= 0 (get-in chk [:data :stale]))))
        (testing "modifying source triggers :vocab/stale"
          (spit (str mini-dst) "\nex:Extra a rdfs:Class .\n" :append true)
          (let [stale (run-cli dir "vocab" "check" "mini")]
            (is (false? (:ok stale)))
            (is (= "vocab/stale" (get-in stale [:error :type])))))))))

(deftest on-demand-loading-requires-explicit-require
  (let [plain (session/open {:sources [{:file "kimun/plain.clj"
                                        :text "(ns plain)\n(relation knows \"A knows B\")\n(knows a b)\n"}]})
        plain-db (:db (session/snapshot plain))]
    (is (not-any? #(str/starts-with? (str %) "vocab.") (keys (db/contexts plain-db)))
        "session without :require vocab.* loads no compiled vocabularies")
    (testing "declare read-project loads inline or classpath vocab.* on demand"
      (let [r (declare/read-project
               [{:file "kimun/use.clj"
                 :text "(ns my.use (:require [vocab.mini :as m]))\n(m/linksTo my.use/Alice m/ThingA)\n"}
                {:file "resources/kimun/vocab/mini.clj"
                 :text "(ns vocab.mini \"Mini\" {:iri \"http://example.org/mini#\" :how :observed :by \"W3C\"})\n(relation linksTo \"Links.\" {:kind :object})\n"}])]
        (is (= "vocab.mini/linksTo" (get-in (first r) [:propositions 0 :r])))
        (is (= {:term "vocab.mini/ThingA"} (get-in (first r) [:propositions 0 :b]))))))
  (testing "real classpath vocab.prov loads only when required"
    (let [s (session/open {:sources [{:file "kimun/prov_demo.clj"
                                      :text "(ns prov.demo (:require [vocab.prov :as prov]))\n(prov/wasDerivedFrom prov.demo/A prov.demo/B)\n"}]})
          d (:db (session/snapshot s))
          ctxs (set (keys (db/contexts d)))
          prov-props (db/q d {:context "vocab.prov"})]
      (is (contains? ctxs "vocab.prov"))
      (is (not (contains? ctxs "vocab.schema")) "unrequired vocabularies are not loaded")
      (is (seq prov-props))
      (is (every? #(= :observed (:how %)) prov-props))
      (is (= "W3C PROVenance Interchange Ontology (PROV-O) Recommendation version 2013-04-30"
             (:by (first prov-props))))
      (is (= 1 (count (db/q d {:context "prov.demo" :r "vocab.prov/wasDerivedFrom"})))))))

(deftest a-declared-vocabulary-is-neither-compiled-nor-checked
  (let [dir (ktu/temp-dir "kimun-vocab-declared-")]
    (spit (str (fs/path dir "x.ttl")) "")
    (testing "SCXML publishes no RDF: vocab.scxml is declared by hand (sources.edn :declared)"
      (is (= "vocab/declared" (get-in (run-cli dir "vocab" "check" "scxml") [:error :type])))
      (is (= "vocab/declared" (get-in (run-cli dir "vocab" "compile" "x.ttl" "--prefix" "scxml") [:error :type]))))))

(deftest a-compiled-vocabulary-that-is-not-in-the-manifest-says-so
  ;; `vocab compile` writes the `.clj` and leaves `sources.edn` alone, so `vocab check` (no
  ;; prefix) used to answer "no compiled vocabularies found" while the file sat right there.
  (when (available?)
    (let [dir (ktu/temp-dir "kimun-vocab-unregistered-")
          out (fs/path dir "resources" "kimun" "vocab" "mini.clj")]
      (fs/create-dirs (fs/path dir "sources"))
      (spit (str (fs/path dir "sources" "mini.ttl")) (slurp "test/fixtures/vocab/mini.ttl"))
      (is (true? (:ok (run-cli dir "vocab" "compile" "sources/mini.ttl"
                               "--prefix" "mini" "--iri" "http://example.org/mini#"
                               "--out" "resources/kimun/vocab/mini.clj"))))
      (is (fs/regular-file? out))
      (let [chk (run-cli dir "vocab" "check")]
        (is (false? (:ok chk)))
        (is (= "vocab/missing" (get-in chk [:error :type])))
        (is (re-find #"sources\.edn" (get-in chk [:error :message]))
            "the message names the manifest, not the directory")
        (is (= ["mini"] (get-in chk [:error :data :compiled]))))
      (testing "naming the prefix still checks it"
        (is (true? (:ok (run-cli dir "vocab" "check" "mini"))))))))
