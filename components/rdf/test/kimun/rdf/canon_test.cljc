(ns kimun.rdf.canon-test
  "Tests for `vocab.canon` SKOS mappings, unqualified canonical symbol use
   and `:canon/shadowed`, `store-namespace`/`store-link` validation, store IRI
   RDF round-trip, and cross-store `(resolve-ref ...)`."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.declaration.interface :as declare]
            [kimun.graph.interface.db :as db]
            [kimun.rdf.iri :as iri]
            [kimun.rdf.turtle :as turtle]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(def ^:private repo (System/getProperty "user.dir"))

(defn- run-cli [cwd & argv]
  (:envelope (command/run (vec argv) {"USER" "tester"} (str cwd) test-sdk/base)))

(deftest vocab-canon-unqualified-use-and-shadowing
  (testing "Bare canonical relation and class resolve to vocab.canon on demand"
    (let [res (declare/read-declarations
               "(ns my.docs)\n(creator guide Alice)\n(type-of Alice Person)\n"
               "kimun/docs.clj")
          s (session/open {:sources [{:file "kimun/docs.clj"
                                      :text "(ns my.docs)\n(creator guide Alice)\n(type-of Alice Person)\n"}]})
          sdb (:db (session/snapshot s))]
      (is (some #(and (= "vocab.canon/creator" (:r %))
                      (= {:term "guide"} (:a %))
                      (= {:term "Alice"} (:b %)))
                (:propositions res)))
      (is (some #(and (= "isa" (:r %))
                      (= {:term "Alice"} (:a %))
                      (= {:term "vocab.canon/Person"} (:b %)))
                (:propositions res)))
      (is (contains? (db/contexts sdb) "vocab.canon"))
      (is (some #(= "vocab.canon/creator" (:r %)) (:propositions sdb)))))

  (testing "Local declaration wins over canonical name and emits :canon/shadowed"
    (let [res (declare/read-declarations
               "(ns my.local)\n(relation title \"Own title\" {:kind :datatype})\n(title doc \"Hola\")\n"
               "kimun/local.clj")]
      (is (some #(= "my.local/title" (:r %)) (:propositions res)))
      (is (= [{:code :canon/shadowed :name "title" :file "kimun/local.clj"}]
             (:warnings res))))))

(deftest store-namespace-and-link-validation-and-rdf-iri
  (let [s (session/open
           {:sources [{:file "kimun/ns.clj"
                       :text "(ns my.ns)\n(store-namespace demo {:iri \"urn:example:store:demo:\"})\n(store-link other {:iri \"urn:example:store:other:\"})\n(relation notes \"Notes\" {:kind :datatype})\n(notes LocalNode \"hello\")\n"}]})
        sdb (:db (session/snapshot s))
        iris (iri/context-iris sdb)
        out (turtle/compile-db sdb {:format :trig})]
    (is (= "demo" (:prefix (db/store-namespace sdb))))
    (is (= "urn:example:store:demo:" (:iri (db/store-namespace sdb))))
    (is (= "urn:example:store:other:" (get-in (db/store-links sdb) ["other" :iri])))
    (is (= "urn:example:store:demo:LocalNode" (iri/term-iri iris "LocalNode")))
    (is (= {:kind :term :name "LocalNode"} (iri/iri->ref iris "urn:example:store:demo:LocalNode")))
    (is (str/includes? (:text out) "<urn:example:store:demo:LocalNode>")))

  (testing "Reserved and duplicate store-namespace prefixes are rejected"
    (is (= :declare/reserved-namespace
           (:type (try (declare/read-declarations
                        "(ns bad.r)\n(store-namespace dcterms {:iri \"urn:x:\"})\n"
                        "bad.clj")
                       nil
                       (catch clojure.lang.ExceptionInfo e (ex-data e))))))
    (is (= :declare/reserved-namespace
           (:type (try (declare/read-declarations
                        "(ns bad.c)\n(store-namespace canon {:iri \"urn:x:\"})\n"
                        "bad.clj")
                       nil
                       (catch clojure.lang.ExceptionInfo e (ex-data e))))))
    (is (= :declare/duplicate-namespace
           (:type (try (declare/read-project
                        [{:file "a.clj" :text "(ns a)\n(store-namespace one {:iri \"urn:one:\"})\n"}
                         {:file "b.clj" :text "(ns b)\n(store-namespace two {:iri \"urn:two:\"})\n"}])
                       nil
                       (catch clojure.lang.ExceptionInfo e (ex-data e))))))))

(deftest cross-store-resolve-ref
  (testing "Live repo resolves dcterms:creator, canon:creator, kimun:PureNamespace, and linked desk:*"
    (let [r-dc (run-cli repo "eval" "--read-only" "--" "(resolve-ref \"dcterms:creator\")")
          v-dc (get-in r-dc [:data :value])
          r-local (run-cli repo "eval" "--read-only" "--" "(resolve-ref \"kimun:PureNamespace\")")
          v-local (get-in r-local [:data :value])]
      (is (true? (:ok r-dc)) (pr-str r-dc))
      (is (= "creator" (:canonical v-dc)))
      (is (some #(= {:ref "canon:creator" :relation "skos:exactMatch"} %) (:matches v-dc)))
      (is (true? (:ok r-local)) (pr-str r-local))
      (is (= "kimun:PureNamespace" (:ref v-local)))
      (is (true? (:exists v-local)))))

  (testing "External store-link term resolves with :exists false until linked by SKOS, and unknown ns raises"
    (let [dir (ktu/temp-dir "kimun-resolve-link-")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "ns.clj"))
            "(ns demo.links (:require [vocab.skos :as skos]))\n(store-namespace acme {:iri \"urn:acme:\"})\n(store-link desk {:iri \"urn:desk:\"})\n(skos/exactMatch LocalTask desk:LinkedTask)\n")
      (let [unlinked (run-cli dir "eval" "--read-only" "--" "(resolve-ref \"desk:Unlinked\")")
            linked (run-cli dir "eval" "--read-only" "--" "(resolve-ref \"desk:LinkedTask\")")
            unknown (run-cli dir "eval" "--read-only" "--" "(resolve-ref \"nope:Thing\")")]
        (is (true? (:ok unlinked)) (pr-str unlinked))
        (is (false? (get-in unlinked [:data :value :exists])))
        (is (= [] (get-in unlinked [:data :value :matches])))
        (is (true? (:ok linked)) (pr-str linked))
        (is (true? (get-in linked [:data :value :exists])))
        (is (= [{:ref "LocalTask" :relation "skos:exactMatch"}]
               (get-in linked [:data :value :matches])))
        (is (false? (:ok unknown)))
        (is (= "ref/unknown-namespace" (get-in unknown [:error :type])))))))
