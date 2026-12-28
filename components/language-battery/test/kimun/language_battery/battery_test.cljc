(ns kimun.language-battery.battery-test
  "The battery of formal languages against the real reference implementations (the semantic
   adapter, `bb semantic-env`) and kimun's own engine: what each row that runs answers, the
   negative control of each level (a case that must fail, and fails), and that no row says
   passed unless its oracle answered in that run. Without the adapter the tests that need
   it are skipped, except under CI (`$CI`), where they fail."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [kimun.kernel.interface.err :as err]
            [kimun.language-battery.interface.battery :as battery]
            [kimun.language-battery.outcome :as outcome]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(defn- available? []
  (try (semantic/health (semantic/engine)) true
       (catch clojure.lang.ExceptionInfo e
         (when (System/getenv "CI") (throw e))
         (println "SKIP battery tests: the semantic adapter is missing; run `bb semantic-env`")
         false)))

(defn- row [answer language level]
  (first (filter #(and (= language (:language %)) (= level (:level %))) (:rows answer))))

(defn- held
  "Check id → whether it held, of `row`."
  [row]
  (into {} (map (juxt :id :ok)) (:checks row)))

(deftest a-check-answers-only-what-was-compared
  (testing "it held, against an oracle"
    (is (= {:id "a" :says "s" :ok true :found "f" :oracle "rdflib 1"}
           (outcome/check "a" "s" (fn [] {:ok true :found "f" :oracle "rdflib 1"})))))
  (testing "a check that held and names no oracle was not made: nothing answered it"
    (let [c (outcome/check "a" "s" (fn [] {:ok true :found "f"}))]
      (is (nil? (:ok c)))
      (is (str/includes? (:could-not-run c) "no reference implementation"))))
  (testing "an exception leaves it not made, with what it said"
    (let [c (outcome/check "a" "s" #(err/raise :semantic/unavailable "no interpreter" {}))]
      (is (nil? (:ok c)))
      (is (= "semantic/unavailable: no interpreter" (:could-not-run c)))))
  (testing "a level: failed over cantTell over passed, and never passed with nothing checked"
    (let [ok {:id "a" :ok true :oracle "o" :found "f"}
          bad {:id "b" :ok false :oracle "o" :found "differs"}
          unmade {:id "c" :ok nil :could-not-run "no oracle"}]
      (is (= "passed" (:result (outcome/of-checks [ok ok]))))
      (is (= "failed" (:result (outcome/of-checks [ok bad unmade]))))
      (is (str/includes? (:why (outcome/of-checks [ok bad])) "[b] differs"))
      (is (= "cantTell" (:result (outcome/of-checks [ok unmade]))))
      (is (= "cantTell" (:result (outcome/of-checks [])))))))

(deftest the-table-is-ten-languages-by-three-levels
  (when (available?)
    (let [answer (battery/run)
          rows (:rows answer)]
      (is (= ["RDF" "SKOS" "SPARQL" "SHACL" "OWL RL" "SCXML" "Prolog" "ELIZA" "Lisp" "SHRDLU"]
             (battery/language-names)
             (distinct (map :language rows))))
      (is (= 30 (count rows)))
      (is (= #{1 2 3} (set (map :level rows))))
      (is (every? #{"passed" "failed" "cantTell" "inapplicable" "untested"} (map :result rows)))
      (is (= 30 (reduce + (vals (:summary answer)))))
      (testing "the rows that run in this version"
        (is (= #{["RDF" 1] ["RDF" 2] ["SKOS" 1] ["SKOS" 2] ["SPARQL" 3]
                 ["SHACL" 1] ["SHACL" 2] ["OWL RL" 1] ["OWL RL" 2]}
               (set (map (juxt :language :level) (filter #(seq (:checks %)) rows))))))
      (testing "a row that does not run says why and which node of the plan it lacks"
        (doseq [r (remove #(seq (:checks %)) rows)]
          (is (not (str/blank? (:why r))) (pr-str r))
          (if (= ["RDF" 3] [(:language r) (:level r)])
            (is (= "inapplicable" (:result r)))
            (do (is (= "untested" (:result r)) (pr-str r))
                (is (seq (:needs r)) (pr-str r))
                (is (every? #(re-matches #"[A-Z]\d+" %) (:needs r)))
                (is (= (count (:needs r)) (count (:missing-first r))) (pr-str r))
                (is (every? #(str/includes? % " ") (:missing-first r)) "each node is said in words")))))
      (testing "what kimun does by sending the case to the oracle is said, and is never passed"
        (is (= #{["SPARQL" 3] ["SHACL" 3] ["OWL RL" 3]}
               (set (map (juxt :language :level) (filter :delegated rows)))))
        (is (not-any? #(= "passed" (:result %)) (filter :delegated rows))))
      (testing "a passed row ran every check against a reference implementation, in this run"
        (let [passed (filter #(= "passed" (:result %)) rows)
              h (:oracles answer)]
          (is (seq passed))
          (doseq [r passed, c (:checks r)]
            (is (true? (:ok c)))
            (is (some #(str/includes? (:oracle c) (str (name %) " " (get h %))) [:rdflib :owlrl :pyoxigraph :pyshacl])
                (pr-str (:oracle c))))))
      (testing "the text reads alone"
        (let [text (battery/text answer)]
          (doseq [said ["level 1 represents" "level 2 conserves" "level 3 runs alike" "passed " "untested "
                        "DELEGATED today: " "Missing first: " "reference implementations in this run: rdflib "
                        "summary: " "RDF · level 1 represents · failed" "SKOS · level 2 conserves · passed"
                        "SHACL · level 2 conserves · " "OWL RL · level 1 represents · " "pyshacl "]]
            (is (str/includes? text said) said))
          (doseq [language (battery/language-names)]
            (is (re-find (re-pattern (str "(?m)^" language " +1 represents ")) text) language)))))))

(deftest rdf-goes-to-propositions-and-back
  (when (available?)
    (let [answer (battery/run {:languages ["rdf"]})]
      (testing "level 1: the dataset as written is not written; with its predicates declared it is, each graph its context, but a thing of both graphs is two terms"
        (is (= "failed" (:result (row answer "RDF" 1))))
        (is (= {"as written" false "predicates declared" true "two graphs, two propositions" true "one identity" false}
               (held (row answer "RDF" 1))))
        (let [[written declared] (:checks (row answer "RDF" 1))]
          (is (= [8 0] [(:expected written) (:got written)]))
          (is (= #{:external-undeclared-predicate} (set (map :what (:lost written)))))
          (is (= [17 17 6] [(:expected declared) (:got declared) (:list-cells declared)]))
          (is (empty? (:lost declared)))))
      (testing "level 2: the statements of each graph come back, the names of the graphs do not"
        (is (= "failed" (:result (row answer "RDF" 2))))
        (is (= {"as written" false "predicates declared" false "graph contents" true}
               (held (row answer "RDF" 2))))
        (let [declared (second (:checks (row answer "RDF" 2)))]
          (is (some #(str/ends-with? % "<http://example.org/g1> .") (:only-dataset declared)))
          (is (some #(str/ends-with? % "<urn:kimun:context:vocab.g1> .") (:only-back declared)))))
      (is (= "inapplicable" (:result (row answer "RDF" 3)))))
    (testing "negative control of level 2: a way back that loses the language of a literal fails where it held"
      (let [spoiled (battery/run {:languages ["rdf"]
                                  :cases {"rdf" {:spoil #(str/replace % "#lang/es \"hola\"" "\"hola\"")}}})]
        (is (false? (get (held (row spoiled "RDF" 2)) "graph contents")))))))

(deftest skos-goes-to-propositions-and-back
  (when (available?)
    (let [answer (battery/run {:languages ["skos"]})]
      (is (= "passed" (:result (row answer "SKOS" 1))))
      (is (= {"all written" true "labels" true} (held (row answer "SKOS" 1))))
      (is (= "passed" (:result (row answer "SKOS" 2))))
      (is (= {"same graph" true "broader stays broader" true} (held (row answer "SKOS" 2))))
      (testing "what the design expected owlrl to deduce, owlrl deduced in this run"
        (let [control (second (:checks (row answer "SKOS" 2)))]
          (is (= {:missing [] :flattened [] :same-deductions-as-the-scheme true} (:got control)))
          (is (= 4 (count (:deduced (:expected control)))))
          (is (str/starts-with? (:oracle control) "owlrl "))))
      (is (= "untested" (:result (row answer "SKOS" 3)))))
    (testing "negative control of level 1: a statement whose predicate no vocabulary declares is left out, and the row fails"
      (let [scheme "@prefix skos: <http://www.w3.org/2004/02/skos/core#> .\n@prefix ex: <http://example.org/animals/> .\nex:a a skos:Concept ; skos:prefLabel \"perro\"@es ; ex:barks true .\n"
            r (row (battery/run {:languages ["skos"] :cases {"skos" {:scheme scheme}}}) "SKOS" 1)
            written (first (:checks r))]
        (is (= "failed" (:result r)))
        (is (= [3 2] [(:expected written) (:got written)]))
        (is (= ["http://example.org/animals/barks"] (map :id (:lost written))))))
    (testing "negative control of level 2: a way back that makes broader transitive is not the scheme, and owlrl sees broader flattened"
      (let [flatten #(str/replace % "(skos/broader vocab.animals/a vocab.animals/b)"
                                  "(skos/broader vocab.animals/a vocab.animals/b)\n(skos/broader vocab.animals/a vocab.animals/c)")
            r (row (battery/run {:languages ["skos"] :cases {"skos" {:spoil flatten}}}) "SKOS" 2)]
        (is (= "failed" (:result r)))
        (is (= {"same graph" false "broader stays broader" false} (held r)))
        (is (str/includes? (:found (second (:checks r))) "broader was flattened"))))))

(def ^:private gente "http://example.org/gente/")
(def ^:private libros "http://example.org/libros/")
(def ^:private sh "http://www.w3.org/ns/shacl#")
(def ^:private a-type "http://www.w3.org/1999/02/22-rdf-syntax-ns#type")

(defn- without-line
  "`text` without its lines that include `part`; it must have one."
  [text part]
  (let [lines (str/split-lines text)]
    (assert (some #(str/includes? % part) lines) (str "no declaration includes " part))
    (str/join "\n" (remove #(str/includes? % part) lines))))

(deftest shacl-shapes-go-to-propositions-and-back
  (when (available?)
    (let [answer (battery/run {:languages ["shacl"]})
          by-id (into {} (map (juxt :id identity)) (:checks (row answer "SHACL" 2)))
          two #{[(str gente "ninguna") (str gente "nombre") (str sh "MinCountConstraintComponent")]
                [(str gente "dos") (str gente "nombre") (str sh "MaxCountConstraintComponent")]}]
      (testing "level 1: the shapes are propositions, and what a constraint points to is a thing, not text"
        (is (= "passed" (:result (row answer "SHACL" 1))))
        (is (= {"all written" true "kept as things" true} (held (row answer "SHACL" 1))))
        (let [[written things] (:checks (row answer "SHACL" 1))]
          (is (= [7 7] [(:expected written) (:got written)]))
          (is (= {:things 4 :typed-values 2} (:expected things) (:got things)))))
      (testing "level 2: the shapes come back, and pyshacl answers the same report with them"
        (is (= "passed" (:result (row answer "SHACL" 2))))
        (is (= {"same shapes" true "same report" true "subclass" true "not targeted" true "report comes back" true}
               (held (row answer "SHACL" 2)))))
      (testing "what the design expected pyshacl to answer, pyshacl answered in this run"
        (is (= {:conforms false :results (vec (sort two))} (:got (by-id "same report")) (:as-written (by-id "same report"))))
        (is (= (conj two [(str gente "alumna") (str gente "nombre") (str sh "MinCountConstraintComponent")])
               (set (:results (:got (by-id "subclass"))))))
        (is (every? #(str/starts-with? (:oracle (by-id %)) "pyshacl ") ["same report" "subclass" "not targeted" "report comes back"]))
        (is (str/starts-with? (:oracle (by-id "same shapes")) "rdflib ")))
      (testing "level 3 is not measured: validating is still sent to pyshacl"
        (is (= "untested" (:result (row answer "SHACL" 3))))
        (is (str/includes? (:delegated (row answer "SHACL" 3)) "pyshacl"))))
    (testing "negative control of level 1: a statement of a shape whose predicate no vocabulary declares is left out, and the row fails"
      (let [shapes "@prefix sh: <http://www.w3.org/ns/shacl#> .\n@prefix ex: <http://example.org/gente/> .\nex:PersonaShape a sh:NodeShape ; sh:targetClass ex:Persona ; ex:nota ex:pendiente ;\n  sh:property [ sh:path ex:nombre ; sh:minCount 1 ] .\n"
            r (row (battery/run {:languages ["shacl"] :cases {"shacl" {:shapes shapes}}}) "SHACL" 1)
            written (first (:checks r))]
        (is (= "failed" (:result r)))
        (is (= [6 5] [(:expected written) (:got written)]))
        (is (= ["http://example.org/gente/nota"] (map :id (:lost written))))))
    (testing "negative control of level 2: a way back that loses the constraint sh:maxCount is not the shapes graph, and pyshacl no longer reports who has two names"
      (let [r (row (battery/run {:languages ["shacl"] :cases {"shacl" {:spoil #(if (str/includes? % "(sh/maxCount ") (without-line % "(sh/maxCount ") %)}}})
                   "SHACL" 2)
            by-id (into {} (map (juxt :id identity)) (:checks r))]
        (is (= "failed" (:result r)))
        (is (= {"same shapes" false "same report" false "subclass" false "not targeted" true "report comes back" true} (held r)))
        (is (= 2 (count (:results (:as-written (by-id "same report"))))))
        (is (= [[(str gente "ninguna") (str gente "nombre") (str sh "MinCountConstraintComponent")]]
               (:results (:got (by-id "same report")))))
        (is (str/includes? (:found (by-id "same report")) "lost: dos on nombre by MaxCountConstraintComponent"))))
    (testing "negative control of the report: a way back that loses who failed is not the report"
      (let [r (row (battery/run {:languages ["shacl"] :cases {"shacl" {:spoil #(if (str/includes? % "(sh/focusNode ") (without-line % "ninguna") %)}}})
                   "SHACL" 2)]
        (is (= "failed" (:result r)))
        (is (= {"same shapes" true "same report" true "subclass" true "not targeted" true "report comes back" false} (held r)))))))

(deftest owl-rl-axioms-go-to-propositions-and-back
  (when (available?)
    (let [answer (battery/run {:languages ["owl rl"]})]
      (testing "level 1: as the design writes it, the facts of a property nobody declared are left out; declared, all is written and a list is one ordered value"
        (is (= "failed" (:result (row answer "OWL RL" 1))))
        (is (= {"as written" false "predicates declared" true "lists" true} (held (row answer "OWL RL" 1))))
        (let [[written declared lists] (:checks (row answer "OWL RL" 1))]
          (is (= [12 10 8] [(:expected written) (:got written) (:list-cells written)]))
          (is (= [[:external-undeclared-predicate (str libros "escribe")]] (distinct (map (juxt :what :id) (:lost written)))))
          (is (= [14 14] [(:expected declared) (:got declared)]))
          (is (empty? (:lost declared)))
          (is (= #{[(str libros "AutoraPremiada") "http://www.w3.org/2002/07/owl#intersectionOf" [(str libros "Autora") (str libros "Premiada")]]
                   [(str libros "coautoraDe") "http://www.w3.org/2002/07/owl#propertyChainAxiom" [(str libros "escribe") (str libros "escritoPor")]]}
                 (set (:expected lists)) (set (:got lists))))))
      (testing "level 2: as written it does not come back; declared it does, and owlrl deduces the same from it"
        (is (= "failed" (:result (row answer "OWL RL" 2))))
        (is (= {"as written" false "predicates declared" true "same deductions" true "open world" true}
               (held (row answer "OWL RL" 2))))
        (let [[written _ same open] (:checks (row answer "OWL RL" 2))]
          (is (= 2 (count (:only-source written))))
          (is (every? #(str/includes? % (str "<" libros "escribe>")) (:only-source written)))
          (testing "what the design expected owlrl to deduce, owlrl deduced in this run"
            (is (= {:missing [] :not-wanted [] :same-deductions-as-the-axioms true} (:got same)))
            (is (= 6 (count (:deduced (:expected same)))))
            (is (str/starts-with? (:oracle same) "owlrl ")))
          (testing "the open world: unknown, and stating it takes nothing back"
            (is (= {:unknown true :taken-back [] :same-as-the-axioms-with-it-stated true} (:got open)))
            (is (str/includes? (:question open) "Editora"))
            (is (str/starts-with? (:oracle open) "owlrl ")))))
      (testing "level 3 is not measured: reasoning is still sent to owlrl"
        (is (= "untested" (:result (row answer "OWL RL" 3))))
        (is (str/includes? (:delegated (row answer "OWL RL" 3)) "owlrl"))))
    (testing "negative control of level 1: a fact whose predicate is of no vocabulary the case knows is left out even with the predicates of the case declared"
      (let [axioms "@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .\n@prefix ex: <http://example.org/libros/> .\nex:Autora rdfs:subClassOf ex:Persona .\nex:ana a ex:Autora ; <http://example.org/otro/admira> ex:berta .\n"
            r (row (battery/run {:languages ["owl rl"] :cases {"owlrl" {:axioms axioms}}}) "OWL RL" 1)
            declared (second (:checks r))]
        (is (= "failed" (:result r)))
        (is (false? (get (held r) "predicates declared")))
        (is (= [3 2] [(:expected declared) (:got declared)]))
        (is (= ["http://example.org/otro/admira"] (map :id (:lost declared))))))
    (testing "negative control of level 2: a way back that loses the axiom that makes parteDe transitive is not the graph, and owlrl no longer deduces what followed from it"
      (let [r (row (battery/run {:languages ["owl rl"]
                                 :cases {"owlrl" {:spoil #(without-line % "owl/TransitiveProperty")}}})
                   "OWL RL" 2)
            same (nth (:checks r) 2)]
        (is (= "failed" (:result r)))
        (is (= {"as written" false "predicates declared" false "same deductions" false "open world" false} (held r)))
        (is (= [(str "<" libros "cap1> <" libros "parteDe> <" libros "coleccion> .")] (:missing (:got same))))
        (is (str/includes? (:found same) "no longer implies"))))
    (testing "negative control of the lists: a way back that turns a property chain around keeps every member and means something else"
      (let [turn #(str/replace % "[vocab.libros/escribe vocab.libros/escritoPor]" "[vocab.libros/escritoPor vocab.libros/escribe]")
            answer (battery/run {:languages ["owl rl"] :cases {"owlrl" {:spoil turn}}})]
        (is (false? (get (held (row answer "OWL RL" 1)) "lists")))
        (is (true? (get (held (row answer "OWL RL" 1)) "predicates declared")) "nothing was left out: only the order changed")
        (is (false? (get (held (row answer "OWL RL" 2)) "same deductions")))
        (is (some #{(str "<" libros "ana> <" libros "coautoraDe> <" libros "berta> .")}
                  (:missing (:got (nth (:checks (row answer "OWL RL" 2)) 2)))))))))

(deftest sparql-and-datalog-are-asked-the-same
  (when (available?)
    (let [r (row (battery/run {:languages ["sparql"]}) "SPARQL" 3)
          by-id (into {} (map (juxt :id identity)) (:checks r))]
      (is (= "failed" (:result r)))
      (is (= {"1" true "2a" false "2b" false "3" false "4a" true "4b" true "5" true "6" true "7" true "8" false}
             (held r)))
      (testing "both answers of a question are in the row"
        (is (= [["Ana" 2] ["Beto" 1]] (sort (:pyoxigraph (by-id "5"))) (sort (:engine (by-id "5")))))
        (is (= #{["registry" "ana" "Ana"] ["registry" "beto" "Beto"] ["contacts" "ana-maria" "Ana"]}
               (set (:pyoxigraph (by-id "7"))) (set (:engine (by-id "7")))))
        (is (every? #(str/starts-with? (:oracle %) "pyoxigraph ") (:checks r))))
      (testing "OPTIONAL: the engine refuses a default, and by hand it answers a value where SPARQL leaves the variable unbound"
        (is (str/includes? (:engine-refused (by-id "2a")) "get-else"))
        (is (some #{["beto" nil]} (:pyoxigraph (by-id "2b"))))
        (is (some #{["beto" ""]} (:engine (by-id "2b")))))
      (testing "the control of the design: SPARQL answers a multiset and the engine a set, and the comparison sees it"
        (is (= {["Ana"] 2 ["Beto"] 1} (frequencies (:pyoxigraph (by-id "8")))))
        (is (= {["Ana"] 1 ["Beto"] 1} (frequencies (:engine (by-id "8")))))
        (is (true? (:same-as-sets (by-id "8"))))
        (is (true? (:same-as-sets (by-id "3"))))))
    (testing "negative control of level 3: a Datalog that asks something else fails, where the right one held"
      (let [wrong [{:id "6" :operator "who has no mail, asked wrong: who has one"
                    :sparql "SELECT ?p WHERE { ?p <registry/called> ?n . FILTER NOT EXISTS { ?p <registry/mail> ?m } }"
                    :datalog '[:find ?pn :where [?e :prop/r "registry/mail"] [?e :prop/a ?p] [?p :term/name ?pn]]}]
            r (row (battery/run {:languages ["sparql"] :cases {"sparql" {:queries wrong}}}) "SPARQL" 3)]
        (is (= "failed" (:result r)))
        (is (= [["beto"]] (:pyoxigraph (first (:checks r)))))
        (is (= #{["ana"] ["ana-maria"]} (set (:engine (first (:checks r))))))
        (is (false? (:same-as-sets (first (:checks r)))))))))

(deftest no-row-passes-when-the-reference-implementations-do-not-answer
  (with-redefs [semantic/health (fn [_] (err/raise :semantic/unavailable "the semantic adapter has no interpreter" {}))]
    (let [answer (battery/run)
          ran (filter #(contains? % :checks) (:rows answer))]
      (is (= 9 (count ran)))
      (is (every? #(= "cantTell" (:result %)) ran))
      (is (every? #(str/includes? (:why %) "the semantic adapter has no interpreter") ran))
      (is (zero? (get (:summary answer) "passed")))
      (is (= 20 (get (:summary answer) "untested")))
      (is (str/includes? (battery/text answer) "reference implementations: NOT AVAILABLE")))))
