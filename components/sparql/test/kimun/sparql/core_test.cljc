(ns kimun.sparql.core-test
  "Tests for `kimun.sparql.core`, SDK `(sparql ...)`, and CLI `kimun sparql`
   (SELECT, ASK, CONSTRUCT, DESCRIBE, typed/lang literals, :contexts, :looked,
   :truncated, read-only rejection, and syntax errors)."
  (:require [babashka.fs :as fs]
            [clojure.test :refer [deftest is testing]]
            [kimun.command.interface :as command]
            [kimun.test-sdk.interface :as test-sdk]
            [kimun.kernel.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.rdf.interface.turtle :as turtle]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.sparql.core :as sparql]
            [kimun.session.interface.session :as session]
            [kimun.test-util.interface :as ktu]))

(defn- available? []
  (try (semantic/health (semantic/engine)) true
       (catch clojure.lang.ExceptionInfo e
         (when (System/getenv "CI") (throw e))
         false)))

(defn- fixture-session []
  (session/open
   {:sources
    [{:file "kimun/demo.clj"
      :text "(ns demo.a {:iri \"https://example.org/a#\"})\n(relation knows \"Knows\" {:kind :object})\n(relation note \"Note\" {:kind :datatype})\n(relation year \"Year\" {:kind :datatype})\n(knows demo.a/Alice demo.a/Bob)\n(note demo.a/Alice #lang/es \"hola\")\n(year demo.a/Alice #xsd/integer \"2026\")\n"}
     {:file "kimun/other.clj"
      :text "(ns demo.b {:iri \"https://example.org/b#\"})\n(relation tag \"Tag\" {:kind :datatype})\n(tag demo.b/Carol \"extra\")\n"}]}))

(defn- run-cli [cwd & argv]
  (:envelope (command/run (vec argv) {"USER" "tester"} (str cwd) test-sdk/base)))

(deftest sparql-forms-literals-contexts-and-looked
  (when (available?)
    (let [db (:db (session/snapshot (fixture-session)))]
      (testing "SELECT maps IRIs back to Kimun refs and preserves :looked"
        (let [res (sparql/query db "PREFIX a: <https://example.org/a#>
                                    SELECT ?x ?y WHERE { ?x a:knows ?y }")]
          (is (= :select (:form res)))
          (is (= ["x" "y"] (:vars res)))
          (is (= [{:x "demo.a/Alice" :y "demo.a/Bob"}] (:rows res)))
          (is (string? (get-in res [:looked :projected-at])))
          (is (= ["demo.a" "demo.b"] (get-in res [:looked :contexts])))
          (is (pos? (get-in res [:looked :triples])))
          (is (re-find #"^pyoxigraph " (get-in res [:looked :engine])))
          (is (integer? (get-in res [:looked :lost])))
          (testing "and what was lost, by kind and reason"
            (is (= (get-in res [:looked :lost]) (reduce + 0 (map :count (get-in res [:looked :lost-what])))))
            (is (every? #(= #{:what :reason :count :example} (set (keys %))) (get-in res [:looked :lost-what]))))))

      (testing "ASK returns boolean"
        (is (true? (:boolean (sparql/query db "PREFIX a: <https://example.org/a#> ASK { a:Alice a:knows a:Bob }"))))
        (is (false? (:boolean (sparql/query db "PREFIX a: <https://example.org/a#> ASK { a:Bob a:knows a:Alice }")))))

      (testing "CONSTRUCT and DESCRIBE return N-Triples string"
        (let [con (sparql/query db "PREFIX a: <https://example.org/a#>
                                    CONSTRUCT { ?y a:knownBy ?x } WHERE { ?x a:knows ?y }")
              desc (sparql/query db "PREFIX a: <https://example.org/a#> DESCRIBE a:Alice")]
          (is (= :construct (:form con)))
          (is (re-find #"knownBy" (:triples con)))
          (is (= :describe (:form desc)))
          (is (re-find #"https://example\.org/a#Alice" (:triples desc)))))

      (testing "Typed and language-tagged literals round-trip cleanly"
        (let [res (sparql/query db "PREFIX a: <https://example.org/a#>
                                    SELECT ?x ?y WHERE {
                                      ?x a:note \"hola\"@es .
                                      ?x a:year ?y .
                                      FILTER(?y = 2026)
                                    }")]
          (is (= [{:x "demo.a/Alice" :y 2026}] (:rows res)))))

      (testing ":contexts filters projected named graphs and :limit sets :truncated"
        (let [scoped (sparql/query db "PREFIX b: <https://example.org/b#>
                                       SELECT ?s WHERE { ?s b:tag ?o }"
                                   {:contexts #{"demo.a"}})
              full-b (sparql/query db "PREFIX b: <https://example.org/b#>
                                       SELECT ?s WHERE { ?s b:tag ?o }"
                                   {:contexts #{"demo.b"}})
              limited (sparql/query db "SELECT ?s ?p ?o WHERE { ?s ?p ?o }" {:limit 2})]
          (is (= [] (:rows scoped)))
          (is (= ["demo.a"] (get-in scoped [:looked :contexts])))
          (is (= [{:s "demo.b/Carol"}] (:rows full-b)))
          (is (= 2 (count (:rows limited))))
          (is (true? (:truncated limited)))))

      (testing "Updates raise :sparql/read-only and syntax errors raise :sparql/query-error"
        (is (= :sparql/read-only
               (:type (try (sparql/query db "INSERT DATA { <http://x> <http://y> <http://z> }") nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e))))))
        (is (= :sparql/query-error
               (:type (try (sparql/query db "SELECT ?x WHERE {") nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e))))))))))

(deftest q-join-answers-like-sparql-on-the-same-graph
  (when (available?)
    (let [s (session/open
             {:sources
              [{:file "kimun/join.clj"
                :text "(ns demo.j {:iri \"https://example.org/j#\"})\n(relation uses \"Uses\")\n(relation partOf \"Part of\")\n(relation port \"Port\")\n(uses demo.j/alice demo.j/x)\n(uses demo.j/bob demo.j/y)\n(uses demo.j/alice demo.j/y)\n(partOf demo.j/alice demo.j/m1)\n(port demo.j/x demo.j/p1)\n(uses demo.j/p1 demo.j/z)\n"}]})
          d (:db (session/snapshot s))
          q-pairs (fn [pattern]
                    (set (map (fn [row] [(get-in row [:row '?a :term]) (get-in row [:row '?b :term])])
                              (db/q d pattern))))
          sparql-pairs (fn [query]
                         (set (map (juxt :a :b) (:rows (sparql/query d query)))))]
      (testing "a two-pattern join with :exact answers what sparql answers (no hierarchy in either)"
        (is (= (q-pairs [{:r "demo.j/uses" :context "demo.j" :a '?a :b '?b :exact true}
                         {:r "demo.j/partOf" :context "demo.j" :a '?a :b "demo.j/m1" :exact true}])
               (sparql-pairs "PREFIX j: <https://example.org/j#> SELECT ?a ?b WHERE { ?a j:uses ?b . ?a j:partOf j:m1 }"))))
      (testing "two hops with a free middle node and free relation"
        (is (= (q-pairs [{:r "demo.j/port" :context "demo.j" :a "demo.j/x" :b '?a :exact true}
                         {:r '?r :context "demo.j" :a '?a :b '?b :exact true}])
               (sparql-pairs "PREFIX j: <https://example.org/j#> SELECT ?a ?b WHERE { j:x j:port ?a . ?a ?r ?b }")))))))

(deftest an-unchanged-graph-is-not-exported-again
  (when (available?)
    (let [db (:db (session/snapshot (fixture-session)))
          compile-db turtle/compile-db
          exports (atom 0)]
      (with-redefs [turtle/compile-db (fn [& args] (swap! exports inc) (apply compile-db args))]
        (let [ask (fn [db & [opts]]
                    (sparql/query db "SELECT ?x WHERE { ?x <demo.a/knows> ?y }" (or opts {})))
              first-answer (ask db)
              again (ask db)]
          (is (= 1 @exports))
          (is (= first-answer again) "same rows and the same :looked, :projected-at included")
          (testing "other contexts are another export"
            (is (= [] (:rows (ask db {:contexts ["demo.b"]}))))
            (is (= 2 @exports))
            (ask db {:contexts #{"demo.b"}})
            (is (= 2 @exports)))
          (testing "another value of db is exported, equal as it may be"
            (ask (with-meta db {:another true}))
            (is (= 3 @exports)))
          (testing "a change in the graph is seen"
            (is (= [] (:rows (ask (assoc db :propositions [])))))
            (is (= 4 @exports)))
          (testing "two queries at once over the same graph export it once"
            (let [db2 (with-meta db {:parallel true})]
              (reset! exports 0)
              (let [rs (doall (map deref (doall (map (fn [_] (future (ask db2))) (range 2)))))]
                (is (= 1 @exports))
                (is (apply = rs))))))))))

(deftest cli-sparql-and-sdk-eval
  (when (available?)
    (let [dir (ktu/temp-dir "kimun-sparql-cli-")
          qfile (fs/path dir "query.rq")]
      (fs/create-dirs (fs/path dir "kimun"))
      (spit (str (fs/path dir "kimun" "demo.clj"))
            "(ns demo.cli {:iri \"https://example.org/cli#\"})\n(relation linksTo \"Links\" {:kind :object})\n(linksTo demo.cli/Alpha demo.cli/Beta)\n")
      (spit (str qfile) "PREFIX c: <https://example.org/cli#>\nSELECT ?a ?b WHERE { ?a c:linksTo ?b }\n")
      (let [r1 (run-cli dir "sparql" "PREFIX c: <https://example.org/cli#> SELECT ?a ?b WHERE { ?a c:linksTo ?b }")
            r2 (run-cli dir "sparql" "-f" "query.rq" "--context" "demo.cli" "--limit" "5")
            r3 (run-cli dir "eval" "--read-only" "--" "(sparql \"PREFIX c: <https://example.org/cli#> ASK { c:Alpha c:linksTo c:Beta }\")")]
        (is (true? (:ok r1)) (pr-str r1))
        (is (= [{:a "demo.cli/Alpha" :b "demo.cli/Beta"}] (get-in r1 [:data :rows])))
        (is (true? (:ok r2)) (pr-str r2))
        (is (= ["demo.cli"] (get-in r2 [:data :looked :contexts])))
        (is (true? (:ok r3)) (pr-str r3))
        (is (true? (get-in r3 [:data :value :boolean])))))))
