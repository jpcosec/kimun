(ns kimun.cli.asking-test
  "A question written wrong fails saying what was wrong, and a name kimun shows in an
   answer asks."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.host.interface :as host]
            [kimun.service.in-process :as main]
            [kimun.test-util.interface :as ktu]))

(defn- project []
  (let [dir (ktu/temp-dir "kimun-asking-")]
    (fs/create-dirs (fs/path dir "kimun"))
    (fs/create-dirs (fs/path dir "docs"))
    (spit (str (fs/path dir "docs" "a.md")) "# a\n")
    (spit (str (fs/path dir "kimun" "p.clj"))
          (str "(ns p {:iri \"urn:t:p:\" :how :declared :by \"t\"})\n"
               "(relation uses \"d\")\n"
               "(relation unused \"d\")\n"
               "(uses Api \"docs/a.md\")\n"
               "(uses \"all docs\" (files \"docs/*.md\"))\n"
               "(reading (files \"docs/*.md\") (fn [doc] (uses (:path doc) (files (:path doc)))))\n"))
    dir))

(defn- run-cli [cwd & argv]
  (let [env (into {} (System/getenv))]
    (:envelope (host/call-with env (str cwd) #(main/run (vec argv) env (str cwd))))))

(defn- answer [dir & argv]
  (let [e (apply run-cli dir argv)]
    (is (:ok e) (pr-str (:error e)))
    (:data e)))

(defn- refusal [dir & argv]
  (let [e (apply run-cli dir argv)]
    (is (not (:ok e)) (pr-str (:data e)))
    (str (get-in e [:error :message]))))

(deftest a-misspelt-question-says-what-was-wrong
  (let [dir (project)]
    (testing "a key of q"
      (let [m (refusal dir "eval" "(q {:relation \"p/uses\"})")]
        (is (str/includes? m ":relation") m)
        (is (str/includes? m ":r, :a, :b") m)))
    (testing "an attribute"
      (doseq [code ["(q '[:find ?a :where [?p :proposition/b ?a]])"
                    "(d-pull [:prop/bee] \"x\")"]]
        (is (str/includes? (refusal dir "eval" code) "no attribute") code))
      (is (str/includes? (refusal dir "eval" "(q '[:find ?a :where [?p :proposition/b ?a]])") ":prop/b")))
    (testing "a relation"
      (doseq [code ["(q {:r \"p/use\"})"
                    "(q '[:find ?p :where [?p :prop/r \"p/use\"]])"
                    "(d-q '[:find ?p :where [?p :prop/r ?r] (not [?p :prop/r \"p/use\"])])"]]
        (let [m (refusal dir "eval" code)]
          (is (str/includes? m "similar: p/uses") (str code " " m)))))
    (testing "a declared relation nothing uses exists"
      (is (= [] (:value (answer dir "eval" "(q {:r \"p/unused\"})"))))
      (is (:ok (run-cli dir "eval" "(q '[:find ?p :where [?p :prop/r \"p/unused\"]])"))))))

(deftest about-path-counts-the-term-once
  (let [dir (project)
        {:keys [results]} (answer (str (fs/path dir "docs")) "declare" "about" "--path" "a.md")
        ids (map (comp :id :proposition) results)]
    (is (some #(= :term (:via %)) results) (pr-str (map :via results)))
    (is (= (count (set ids)) (count ids)) (pr-str (map (juxt :via (comp :a :proposition)) results)))))

(deftest sparql-asks-with-the-names-it-shows
  (let [dir (project)]
    (is (seq (:rows (answer dir "sparql" "SELECT ?b WHERE { <Api> <p/uses> ?b }"))))
    (is (str/includes? (refusal dir "sparql" "SELECT ?a WHERE { ?a <p/use> ?b }") "similar: p/uses"))
    (is (:ok (run-cli dir "sparql" "SELECT ?a WHERE { ?a ?r ?b FILTER(?a<?b && ?b>?a) }")))))

(deftest the-help-of-sparql-has-an-example-that-runs
  (let [usage (:usage (answer (project) "help" "sparql"))]
    (is (str/includes? usage "<context/relation>"))
    (is (:ok (run-cli (project) "sparql" (second (re-find #"sparql '([^']+)'" usage)))))))

(deftest a-search-without-hits-points-to-grep
  (let [dir (project)]
    (is (some #(str/includes? % "kimun grep") (:warnings (run-cli dir "search" "zzzqqq"))))))
