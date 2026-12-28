(ns kimun.language-battery.owlrl
  "The OWL RL case of the battery (docs/v2/drafts/bateria-lenguajes-formales.md §4.5), levels
   1 and 2: a graph of axioms and facts goes to propositions and comes back; rdflib says
   whether it is the same graph, and owlrl whether it still means the same: it deduces the
   same, and what nobody stated stays unknown. The graph is measured twice: as written, and
   with each of its predicates declared a property, which is what kimun's only translator
   from RDF (the vocabulary compiler) asks for before it writes a statement."
  (:require [clojure.edn :as edn]
            [clojure.set :as set]
            [clojure.string :as str]
            [kimun.language-battery.outcome :as outcome]
            [kimun.language-battery.roundtrip :as roundtrip]
            [kimun.language-battery.translate :as translate]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(def ^:private rdf-ns "http://www.w3.org/1999/02/22-rdf-syntax-ns#")

(defn- source-lists
  "The lists of `triples` as rdflib read them: `#{[subject predicate [member …]]}` IRIs, one
   per statement whose object is the head of a list."
  [triples]
  (let [by (fn [p] (into {} (for [t triples :when (= (str rdf-ns p) (:iri (:p t)))] [(:bnode (:s t)) (:o t)])))
        firsts (by "first")
        rests (by "rest")
        members (fn [head] (loop [cell head acc []]
                             (if (and cell (contains? firsts cell) (< (count acc) (count triples)))
                               (recur (:bnode (rests cell)) (conj acc (:iri (firsts cell))))
                               acc)))]
    (set (for [{:keys [s p o]} triples
               :when (and (:bnode o) (contains? firsts (:bnode o)) (not (#{(str rdf-ns "rest")} (:iri p))))]
           [(:iri s) (:iri p) (members (:bnode o))]))))

(defn- lists-kept
  "The check that each axiom that uses a list is one proposition whose value is the
   members of the list, in order."
  [{:keys [triples contexts db]} oracle]
  (let [wanted (source-lists triples)
        in? (set (map :context contexts))
        iri-of (fn [prop node] (first (translate/statement-iris db (assoc prop :a node))))
        got (set (for [prop (:propositions db)
                       :when (and (in? (:context prop)) (vector? (:b prop)))
                       :let [[s p] (translate/statement-iris db prop)]]
                   [s p (mapv #(iri-of prop %) (:b prop))]))
        local #(last (str/split (str %) #"[/#]"))
        line (fn [[s p ms]] (str (local s) " " (local p) " (" (str/join " " (map local ms)) ")"))]
    {:ok (and (seq wanted) (= wanted got))
     :oracle oracle
     :expected (vec (sort wanted))
     :got (vec (sort got))
     :found (if (= wanted got)
              (str (count got) " of " (count wanted) " axioms with a list are one proposition whose value is the list in order: "
                   (str/join "; " (map line (sort got))))
              (str (count (set/intersection wanted got)) " of " (count wanted) " axioms with a list are a proposition with the same members in the same order; the graph has "
                   (str/join "; " (map line (sort wanted))) " and the propositions have "
                   (if (seq got) (str/join "; " (map line (sort got))) "none")))}))

(defn- nt-line
  "`[s p o]` IRIs as the N-Triples line owlrl's answer would hold."
  [[s p o]]
  (str "<" s "> <" p "> <" o "> ."))

(defn- deductions
  "What owlrl deduces from the Turtle `text`: the lines of its answer as a set, and the
   statements of `text` as N-Triples."
  [en text]
  (let [lines #(set (map str/trim (remove str/blank? (str/split-lines %))))
        r (semantic/reason en {:text text :format :turtle} :owlrl)]
    {:engine (:engine r)
     :stated (lines (:text (semantic/serialize en text :turtle :nt)))
     :inferred (lines (:inferred r))}))

(defn- same-deductions
  "The check that owlrl deduces from what came back what it deduces from the axioms: what
   the design says follows, follows, and what it says does not, is neither deduced nor stated."
  [en {:keys [text back]} case-edn]
  (let [source (deductions en text)
        returned (deductions en (:text back))
        wanted (map nt-line (:deduced case-edn))
        unwanted (map nt-line (:not-deduced case-edn))
        missing (remove (:inferred returned) wanted)
        not-wanted (filter #(or ((:inferred returned) %) ((:stated returned) %)) unwanted)
        gone (sort (set/difference (:inferred source) (:inferred returned)))
        added (sort (set/difference (:inferred returned) (:inferred source)))
        same? (= (:inferred source) (:inferred returned))]
    {:ok (and (empty? missing) (empty? not-wanted) same?)
     :oracle (:engine returned)
     :expected {:deduced (vec wanted) :not-deduced (vec unwanted)}
     :got {:missing (vec missing) :not-wanted (vec not-wanted) :same-deductions-as-the-axioms same?}
     :no-longer-deduced (vec gone)
     :newly-deduced (vec added)
     :found (cond
              (seq not-wanted) (str "what came back states or implies what does not follow: " (str/join " " not-wanted))
              (seq missing) (str "what came back no longer implies " (str/join " " missing)
                                 " (owlrl deduces " (count (:inferred returned)) " statements from it and "
                                 (count (:inferred source)) " from the axioms)")
              (not same?) (str "owlrl deduces " (count (:inferred returned)) " statements from what came back and "
                               (count (:inferred source)) " from the axioms"
                               (when (seq gone) (str "; no longer deduced: " (str/join " " gone)))
                               (when (seq added) (str "; newly deduced: " (str/join " " added))))
              :else (str "from what came back owlrl deduces the same " (count (:inferred returned))
                         " statements as from the axioms, the " (count wanted) " the design expected among them (by subclass, domain, inverse, transitivity, intersection and property chain), and not the "
                         (count unwanted) " it said does not follow"))}))

(defn- open-world
  "The control of the design: the question of `:open-world` is not answered: what came back
   neither states nor implies it, and stating it takes nothing back, as with the axioms as
   written."
  [en {:keys [text back]} case-edn]
  (let [question (nt-line (:open-world case-edn))
        with #(str % "\n" question "\n")
        returned (deductions en (:text back))
        returned+ (deductions en (with (:text back)))
        source+ (deductions en (with text))
        unknown? (not (or ((:inferred returned) question) ((:stated returned) question)))
        taken-back (sort (set/difference (:inferred returned) (:inferred returned+) #{question}))
        same? (= (:inferred source+) (:inferred returned+))]
    {:ok (and unknown? (empty? taken-back) same?)
     :oracle (:engine returned)
     :question question
     :got {:unknown unknown? :taken-back (vec taken-back) :same-as-the-axioms-with-it-stated same?}
     :found (cond
              (not unknown?) (str "what came back answers the question: it states or implies " question)
              (seq taken-back) (str "stating " question " takes back " (count taken-back) " deductions: " (str/join " " taken-back))
              (not same?) (str "with " question " stated, owlrl deduces " (count (:inferred returned+))
                               " statements from what came back and " (count (:inferred source+)) " from the axioms")
              :else (str "what came back neither states nor implies " question
                         ", and stating it takes nothing back: owlrl still deduces the " (count (:inferred returned))
                         " statements and " (count (set/difference (:inferred returned+) (:inferred returned)))
                         " more, the same as from the axioms. owlrl never answers «false», and the way kimun asks it does not show an inconsistency: this control measures that the answer stays unknown, not that nothing denies it"))}))

(defn run
  "The checks of the OWL RL case by level, `{1 [...] 2 [...]}`, made with the semantic
   engine `en`, whose versions are `health`. `opts`: `:axioms` another Turtle in place of the
   one of the case and `:spoil` a function of the declarations applied before they are read
   back (both for the controls of the tests)."
  [{:keys [en health]} opts]
  (let [case-edn (edn/read-string (translate/resource-text "owlrl/case.edn"))
        text (or (:axioms opts) (translate/resource-text (str "owlrl/" (:axioms case-edn))))
        spoil (or (:spoil opts) identity)
        rdflib (str "rdflib " (:rdflib health))
        reads (str rdflib " (it reads the axioms)")
        iso (str rdflib " (isomorphic)")
        written (delay (roundtrip/reading en text case-edn spoil))
        declared (delay (roundtrip/reading en (roundtrip/declared-text text (:triples @written) (:namespace case-edn)) case-edn spoil))]
    {1 [(outcome/check "as written" "the axioms and facts as written: every statement becomes a proposition, none left out"
                       #(roundtrip/all-written @written reads))
        (outcome/check "predicates declared" "the same graph with each predicate of the case declared a property (rdf:Property): every statement becomes a proposition"
                       #(roundtrip/all-written @declared reads))
        (outcome/check "lists" "an axiom that uses a list (owl:intersectionOf, owl:propertyChainAxiom) is one proposition with the members in order (predicates declared)"
                       #(lists-kept @declared reads))]
     2 [(outcome/check "as written" "the axioms and facts as written: graph → propositions → Turtle is isomorphic to the graph"
                       #(roundtrip/same-graph en @written iso "the graph"))
        (outcome/check "predicates declared" "the same with each predicate of the case declared a property"
                       #(roundtrip/same-graph en @declared iso "the graph"))
        (outcome/check "same deductions" "what comes back means the same: owlrl deduces from it what it deduces from the axioms, and not what does not follow (predicates declared)"
                       #(same-deductions en @declared case-edn))
        (outcome/check "open world" "control: whether ana is an Editora stays unknown: not deduced, and stating it takes nothing back (predicates declared)"
                       #(open-world en @declared case-edn))]}))
