(ns kimun.language-battery.shacl
  "The SHACL case of the battery (docs/v2/drafts/bateria-lenguajes-formales.md §4.4), levels
   1 and 2: a shapes graph goes to propositions and comes back; rdflib says whether it is the
   same graph, and pyshacl whether it still means the same: validating the same data with
   what came back gives the report the shapes as written give. The report itself, written as
   RDF, goes and comes back too."
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.string :as str]
            [kimun.language-battery.outcome :as outcome]
            [kimun.language-battery.roundtrip :as roundtrip]
            [kimun.language-battery.translate :as translate]
            [kimun.rdf.interface.turtle :as turtle]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(defn- kept-as-things
  "The check that nothing of a shape is kept as text: each statement of the shapes graph
   that points to a thing (the class, the path, the datatype) is a proposition between
   things, and each typed value (a count) is a typed value."
  [{:keys [triples contexts db]} oracle]
  (let [in? (set (map :context contexts))
        props (filter #(in? (:context %)) (:propositions db))
        typed? #(and (:datatype %) (not (:lang %)))
        things (frequencies (for [{:keys [p o]} triples :when (:iri o)] [(:iri p) (:iri o)]))
        values (frequencies (for [{:keys [p o]} triples :when (typed? o)] [(:iri p) (:literal o)]))
        as-things (frequencies (for [prop props
                                     :let [[_ p o] (translate/statement-iris db prop)]
                                     :when o]
                                 [p o]))
        as-values (frequencies (for [prop props
                                     :let [b (:b prop)]
                                     :when (and (map? b) (typed? b))]
                                 [(second (translate/statement-iris db prop)) (:literal b)]))
        n-of #(reduce + (vals %))
        kept (fn [wanted got] (reduce + (for [[k n] wanted] (min n (get got k 0)))))
        kept-things (kept things as-things)
        kept-values (kept values as-values)]
    {:ok (and (pos? (n-of things)) (pos? (n-of values))
              (= (n-of things) kept-things) (= (n-of values) kept-values))
     :oracle oracle
     :expected {:things (n-of things) :typed-values (n-of values)}
     :got {:things kept-things :typed-values kept-values}
     :found (str kept-things " of " (n-of things) " statements that point to a thing (the kind of shape, the class, the path, the datatype) are propositions between things, and "
                 kept-values " of " (n-of values) " typed values (the counts) are typed values, not text")}))

(defn- judged
  "What pyshacl answers of `data` against `shapes` (Turtle both): `{:engine :conforms
   :results #{[focus path component]} :answer the-whole-answer}`."
  [en data shapes]
  (let [r (semantic/validate en {:text data :format :turtle} {:text shapes :format :turtle})
        bare #(some-> % (str/replace #"^<|>$" ""))]
    {:engine (:engine r)
     :conforms (:conforms r)
     :results (set (map (fn [x] [(bare (:focus x)) (bare (:path x)) (bare (:constraint_component x))]) (:results r)))
     :answer r}))

(defn- said
  "Results `[focus path component]` in a line, each by the last part of its IRIs."
  [results]
  (let [local #(last (str/split (str %) #"[/#]"))]
    (if (empty? results)
      "no result"
      (str/join ", " (for [[f p c] (sort results)] (str (local f) " on " (local p) " by " (local c)))))))

(defn- same-report
  "The check that pyshacl answers of the data the same with the shapes that came back
   (`returned`) as with the shapes as written (`source`), and that this is what the design
   expected (`expected`, `{:conforms :results}`)."
  [source returned expected]
  (let [wanted (set (:results expected))
        same? (and (= (:conforms source) (:conforms returned)) (= (:results source) (:results returned)))
        as-designed? (and (= (:conforms expected) (:conforms source)) (= wanted (:results source)))]
    {:ok (and same? as-designed?)
     :oracle (:engine returned)
     :expected {:conforms (:conforms expected) :results (vec (sort wanted))}
     :got {:conforms (:conforms returned) :results (vec (sort (:results returned)))}
     :as-written {:conforms (:conforms source) :results (vec (sort (:results source)))}
     :found (cond
              (not same?)
              (str "the report changed: with the shapes as written pyshacl answers conforms " (:conforms source) " and "
                   (count (:results source)) " results (" (said (:results source)) "); with what came back, conforms "
                   (:conforms returned) " and " (count (:results returned)) " (" (said (:results returned)) ")"
                   (when-let [gone (seq (set/difference (:results source) (:results returned)))] (str "; lost: " (said gone)))
                   (when-let [added (seq (set/difference (:results returned) (:results source)))] (str "; added: " (said added))))
              (not as-designed?)
              (str "the same report with what came back, but not the one the design expected: pyshacl answers conforms "
                   (:conforms source) " and " (said (:results source)) "; the design expected conforms "
                   (:conforms expected) " and " (said wanted))
              :else
              (str "with what came back pyshacl answers what it answers with the shapes as written: conforms "
                   (:conforms returned) " and " (count (:results returned)) " results: " (said (:results returned))))}))

(defn- not-judged
  "The control of the design: the node `iri`, which the data names and has no type the
   shape targets, gives no result, with the shapes as written and with what came back."
  [source returned data-triples iri]
  (let [named? (some #(= iri (:iri (:s %))) data-triples)
        focus (fn [j] (filter #(= iri (first %)) (:results j)))]
    (if-not named?
      {:ok nil :could-not-run (str "the data does not name <" iri ">")}
      {:ok (and (empty? (focus source)) (empty? (focus returned)))
       :oracle (:engine returned)
       :expected 0
       :got (count (focus returned))
       :found (str "<" iri "> gets " (count (focus returned)) " results with what came back and "
                   (count (focus source)) " with the shapes as written: a shape judges only what it targets")})))

(defn- report-turtle
  "The validation report of pyshacl's `answer` as Turtle: an sh:ValidationReport with one
   sh:ValidationResult per result, each with what the answer says of it."
  [{:keys [conforms results]}]
  (let [field (fn [p v] (when v (str " ; sh:" p " " v)))
        result (fn [{:keys [focus path value severity source_shape constraint_component message]}]
                 (str "[ a sh:ValidationResult"
                      (field "focusNode" focus) (field "resultPath" path) (field "value" value)
                      (field "resultSeverity" severity) (field "sourceShape" source_shape)
                      (field "sourceConstraintComponent" constraint_component)
                      (field "resultMessage" (when message (turtle/nt-term {:lex message})))
                      " ]"))]
    (str "@prefix sh: <http://www.w3.org/ns/shacl#> .\n"
         "[] a sh:ValidationReport ; sh:conforms " (boolean conforms)
         (when (seq results) (str " ;\n  sh:result " (str/join " ,\n    " (map result results))))
         " .\n")))

(defn- report-comes-back
  "The check that the report pyshacl answered (`judged`), written as RDF, goes to
   propositions and comes back the same graph for rdflib, nothing left out."
  [en judged how spoil rdflib]
  (let [r (roundtrip/reading en (report-turtle (:answer judged)) (assoc how :prefix "report") spoil)
        written (roundtrip/all-written r rdflib)
        same (roundtrip/same-graph en r rdflib "the report")]
    {:ok (and (:ok written) (:ok same))
     :oracle (str (:engine judged) " (it answers the report) and " rdflib " (isomorphic)")
     :expected (:expected written)
     :got (:got written)
     :lost (:lost written)
     :only-back (:only-back same)
     :only-report (:only-source same)
     :found (str "the report (" (count (:results judged)) " results) as RDF: " (:found written) "; " (:found same))}))

(defn run
  "The checks of the SHACL case by level, `{1 [...] 2 [...]}`, made with the semantic engine
   `en`, whose versions are `health`. `opts`: `:shapes` another Turtle in place of the
   shapes of the case and `:spoil` a function of the declarations applied before they are
   read back (both for the controls of the tests)."
  [{:keys [en health]} opts]
  (let [case-edn (edn/read-string (translate/resource-text "shacl/case.edn"))
        text (or (:shapes opts) (translate/resource-text (str "shacl/" (:shapes case-edn))))
        spoil (or (:spoil opts) identity)
        rdflib (str "rdflib " (:rdflib health))
        people (translate/resource-text (str "shacl/" (:data case-edn)))
        with-subclass (str people "\n" (translate/resource-text (str "shacl/" (:subclass-data case-edn))))
        r (delay (roundtrip/reading en text case-edn spoil))
        back #(:text (:back @r))
        source (delay (judged en people text))
        returned (delay (judged en people (back)))]
    {1 [(outcome/check "all written" "every statement of the shapes graph becomes a proposition, none left out"
                       #(roundtrip/all-written @r (str rdflib " (it reads the shapes)")))
        (outcome/check "kept as things" "nothing of a shape is kept as text: what a constraint points to is a thing of the graph and a count is a typed value"
                       #(kept-as-things @r (str rdflib " (it reads the shapes)")))]
     2 [(outcome/check "same shapes" "shapes → propositions → Turtle is isomorphic to the shapes graph"
                       #(roundtrip/same-graph en @r (str rdflib " (isomorphic)") "the shapes graph"))
        (outcome/check "same report" "what comes back means the same: of three people (one name, none, two) pyshacl answers the report it answers with the shapes as written, which is the one the design expected"
                       #(same-report @source @returned (:expected case-edn)))
        (outcome/check "subclass" "the same with an instance of a subclass of the class the shape targets: it is judged too"
                       #(same-report (judged en with-subclass text) (judged en with-subclass (back)) (:expected-with-subclass case-edn)))
        (outcome/check "not targeted" "control: a node that is not of the class and has no name gives no result, before and after"
                       #(not-judged @source @returned (translate/graph-triples en people) (:not-targeted case-edn)))
        (outcome/check "report comes back" "the validation report, written as RDF from what pyshacl answers with what came back, goes to propositions and comes back isomorphic"
                       #(report-comes-back en @returned case-edn spoil rdflib))]}))
