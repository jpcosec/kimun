(ns kimun.language-battery.rdf
  "The RDF case of the battery (docs/v2/drafts/bateria-lenguajes-formales.md §4.1), levels 1
   and 2: a dataset of two named graphs goes to propositions and comes back, and rdflib says
   whether what comes back is the dataset. The dataset is measured twice: as written, and
   with each of its predicates declared a property, which is what kimun's only translator
   from RDF (the vocabulary compiler) asks for before it writes a statement."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [kimun.language-battery.outcome :as outcome]
            [kimun.language-battery.translate :as translate]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(defn- declared-text
  "The TriG `text` plus, in each graph, one statement per predicate it uses saying the
   predicate is an rdf:Property."
  [text quads]
  (str text
       "\n# added by the battery: each predicate declared a property, in the graph that uses it\n"
       (str/join
        (for [[g ts] (sort-by key (group-by :g quads))]
          (str "<" g "> {\n"
               (str/join (for [p (sort (distinct (map (comp :iri :p) ts)))]
                           (str "  <" p "> <" translate/rdf-type "> <" translate/rdf-property "> .\n")))
               "}\n")))))

(defn- reading
  "A dataset `text` taken to propositions and back: its statements as pyoxigraph reads
   them, how many rdflib reads, the contexts the compiler wrote (through `spoil`, a function
   of the declarations of a context that tests use to break the way back), the db that
   reads them and the TriG the export writes."
  [en text case-edn spoil]
  (let [quads (translate/dataset-quads en text)
        contexts (translate/->propositions quads case-edn)
        db (translate/read-db (map #(update % :text spoil) contexts))]
    {:text text
     :quads quads
     :rdflib-statements (count (remove str/blank? (str/split-lines (:text (semantic/serialize en text :trig :nquads)))))
     :contexts contexts
     :db db
     :back (translate/export db (map :context contexts) :trig)}))

(defn- lost-summary
  "The reasons of `lost`, each with how many statements it lost."
  [lost]
  (str/join "; " (for [[what n] (sort-by key (frequencies (map :what lost)))]
                   (str n " " (subs (str what) 1)))))

(def ^:private list-cells
  "The predicates of the cells of an RDF list, which the translator folds into one ordered value."
  #{"http://www.w3.org/1999/02/22-rdf-syntax-ns#first" "http://www.w3.org/1999/02/22-rdf-syntax-ns#rest"})

(defn- all-written
  "The check that every statement of `r` became a proposition: none in `:lost`, and as many
   propositions as statements once the cells of a list count as the one value they make."
  [{:keys [quads rdflib-statements contexts]} oracle]
  (let [lost (mapcat :lost contexts)
        written (reduce + (map :propositions contexts))
        n (count quads)
        cells (count (filter #(list-cells (:iri (:p %))) quads))
        own (- n cells)]
    {:ok (and (empty? lost) (= own written) (= n rdflib-statements))
     :oracle oracle
     :expected own
     :got written
     :statements n
     :list-cells cells
     :lost (mapv #(dissoc % :triple) lost)
     :found (str written " of " own " statements written as propositions"
                 (when (pos? cells) (str " (the dataset has " n ": the other " cells " are the cells of its list, which is kept as one ordered value)"))
                 (if (empty? lost)
                   (str ", in " (count contexts) " contexts; none left out")
                   (str "; " (count lost) " left out: " (lost-summary lost)
                        " (the translator writes a statement only when its predicate is declared a property)")))}))

(defn- props-saying
  "The propositions of `db` in `contexts` that say `triple`, as the export writes it."
  [db contexts triple]
  (filter #(and (contains? (set contexts) (:context %)) (= triple (translate/statement-iris db %)))
          (:propositions db)))

(defn- two-propositions
  "The control of the design: the statement both graphs hold is two propositions, and
   taking it out of one graph leaves the one of the other."
  [{:keys [quads contexts db]} case-edn oracle]
  (let [[s p o :as triple] (:in-both-graphs case-edn)
        same? (fn [q] (= triple [(:iri (:s q)) (:iri (:p q)) (:iri (:o q))]))
        graphs (sort (map :g (filter same? quads)))
        names (map :context contexts)
        before (props-saying db names triple)
        without (remove #(and (same? %) (= (first graphs) (:g %))) quads)
        after-contexts (translate/->propositions without case-edn)
        after (props-saying (translate/read-db after-contexts) (map :context after-contexts) triple)
        context-of (into {} (map (juxt :graph :context) contexts))]
    (if (not= 2 (count graphs))
      {:ok nil :could-not-run (str "the dataset holds <" s "> <" p "> <" o "> in " (count graphs) " graphs, not in two")}
      {:ok (and (= 2 (count before))
                (= (set (map context-of graphs)) (set (map :context before)))
                (= [(context-of (second graphs))] (mapv :context after)))
       :oracle oracle
       :expected {:propositions 2 :after-removing 1}
       :got {:propositions (count before) :after-removing (count after)}
       :found (str "the statement the two graphs share is " (count before) " propositions (contexts "
                   (str/join ", " (sort (map :context before))) "); taken out of <" (first graphs) ">, "
                   (count after) " remains" (when (seq after) (str " (in " (str/join ", " (map :context after)) ")")))})))

(defn- one-name-each
  "The check that a thing both graphs of the dataset as written (`quads`) name is one term
   of kimun's graph."
  [quads {:keys [contexts db]} oracle]
  (let [graphs-of (reduce (fn [acc q]
                            (reduce #(update %1 %2 (fnil conj #{}) (:g q)) acc (keep :iri [(:s q) (:o q)])))
                          {} quads)
        shared (sort (for [[i gs] graphs-of :when (< 1 (count gs))] i))
        names (translate/names-by-iri db (map :context contexts))
        split (for [i shared :when (not= 1 (count (names i)))] [i (sort (names i))])]
    {:ok (and (seq shared) (empty? split))
     :oracle oracle
     :expected (count shared)
     :got (- (count shared) (count split))
     :found (if (empty? split)
              (str (count shared) " things named in both graphs, each one term")
              (str (count split) " of " (count shared) " things named in both graphs are a different term in each context: "
                   (str/join "; " (for [[i ns] (take 2 split)] (str "<" i "> is " (str/join " and " ns))))
                   (when (< 2 (count split)) "; …")
                   " (the translator names a term after its context, so the two graphs share no term)"))}))

(defn- same-dataset
  "The check that what came back is the dataset, graph by graph, for rdflib."
  [en {:keys [text back]} oracle]
  (let [r (semantic/isomorphic en {:text (:text back) :format :trig} {:text text :format :trig})
        graph #(second (re-find #" <([^<>]*)> \.$" %))
        here (distinct (keep graph (:only-a r)))
        there (distinct (keep graph (:only-b r)))]
    {:ok (true? (:isomorphic r))
     :oracle oracle
     :only-back (:only-a r)
     :only-dataset (:only-b r)
     :found (cond
              (:isomorphic r) "the TriG that comes back is isomorphic to the dataset, graph by graph"
              (empty? (:only-a r)) (str "nothing comes back: " (count (:only-b r)) " statements of the dataset are missing")
              :else (str "not isomorphic: " (count (:only-b r)) " statements of the dataset are missing and "
                         (count (:only-a r)) " came back that it does not have; the dataset names its graphs <"
                         (str/join ">, <" (sort there)) "> and they come back as <" (str/join ">, <" (sort here)) ">"))}))

(defn- same-graph-contents
  "The check that each graph comes back with its own statements, its name left aside."
  [en {:keys [quads contexts db]} oracle]
  (let [per (for [{:keys [graph context]} contexts
                  :let [back (translate/export db [context] :turtle)
                        r (semantic/isomorphic en {:text (:text back) :format :turtle}
                                               {:text (translate/n-triples (filter #(= graph (:g %)) quads)) :format :nt})]]
              {:graph graph :isomorphic (:isomorphic r) :only-back (:only-a r) :only-dataset (:only-b r)})
        bad (remove :isomorphic per)]
    {:ok (and (seq per) (empty? bad))
     :oracle oracle
     :graphs (vec per)
     :found (if (empty? bad)
              (str "the statements of each of the " (count per) " graphs come back isomorphic (literals, blank node and list included)")
              (str (count bad) " of " (count per) " graphs do not come back with their statements: <"
                   (str/join ">, <" (map :graph bad)) ">"))}))

(defn run
  "The checks of the RDF case by level, `{1 [...] 2 [...]}`, made with the semantic engine
   `en`, whose versions are `health`. `opts`: `:dataset` another TriG in place of the one of
   the case and `:spoil` a function of the declarations of a context applied before they are
   read back (both for the controls of the tests)."
  [{:keys [en health]} opts]
  (let [case-edn (edn/read-string (translate/resource-text "rdf/case.edn"))
        text (or (:dataset opts) (translate/resource-text (str "rdf/" (:dataset case-edn))))
        spoil (or (:spoil opts) identity)
        rdflib (str "rdflib " (:rdflib health))
        readers (str rdflib " and pyoxigraph " (:pyoxigraph health) " (they read the dataset)")
        written (delay (reading en text case-edn spoil))
        declared (delay (reading en (declared-text text (:quads @written)) case-edn spoil))]
    {1 [(outcome/check "as written" "the dataset as written: every statement becomes a proposition, none left out"
                       #(all-written @written readers))
        (outcome/check "predicates declared" "the same dataset with each predicate declared a property (rdf:Property): every statement becomes a proposition"
                       #(all-written @declared readers))
        (outcome/check "two graphs, two propositions" "control: the statement that is in both graphs is two propositions, and taking it out of one graph leaves the other (predicates declared)"
                       #(two-propositions @declared case-edn readers))
        (outcome/check "one identity" "a thing the two graphs name is one term of the graph of kimun (predicates declared)"
                       #(one-name-each (:quads @written) @declared readers))]
     2 [(outcome/check "as written" "the dataset as written: dataset → propositions → TriG is isomorphic to the dataset, graph by graph"
                       #(same-dataset en @written (str rdflib " (isomorphic)")))
        (outcome/check "predicates declared" "the same with each predicate declared a property"
                       #(same-dataset en @declared (str rdflib " (isomorphic)")))
        (outcome/check "graph contents" "each graph comes back with its own statements, its name left aside (predicates declared)"
                       #(same-graph-contents en @declared (str rdflib " (isomorphic)")))]}))
