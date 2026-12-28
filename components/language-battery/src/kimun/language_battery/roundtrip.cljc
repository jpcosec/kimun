(ns kimun.language-battery.roundtrip
  "What the cases that are one RDF graph share (SHACL, OWL RL): the graph goes to
   propositions and comes back, every statement written and none left out, and rdflib says
   whether what comes back is the graph."
  (:require [clojure.string :as str]
            [kimun.language-battery.translate :as translate]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]))

(def ^:private rdf-ns "http://www.w3.org/1999/02/22-rdf-syntax-ns#")

(def ^:private list-cells
  "The predicates of the cells of an RDF list, which the translator folds into one ordered value."
  #{(str rdf-ns "first") (str rdf-ns "rest")})

(defn reading
  "The Turtle `text` taken to propositions and back: its statements as rdflib reads them,
   the context the compiler wrote (through `spoil`, a function of its declarations that
   tests use to break the way back), the db that reads it and the Turtle that comes back.
   `how` as in `kimun.language-battery.translate/->propositions`."
  [en text how spoil]
  (let [triples (translate/graph-triples en text)
        contexts (translate/->propositions triples how)
        db (translate/read-db (map #(update % :text spoil) contexts))]
    {:text text
     :triples triples
     :contexts contexts
     :db db
     :back (translate/export db (map :context contexts) :turtle)}))

(defn declared-text
  "The Turtle `text` plus one statement per predicate of `namespace` its `triples` use,
   saying the predicate is an rdf:Property."
  [text triples namespace]
  (str text
       "\n# added by the battery: each predicate of the case declared a property\n"
       (str/join (for [p (sort (distinct (map (comp :iri :p) triples)))
                       :when (str/starts-with? p namespace)]
                   (str "<" p "> <" translate/rdf-type "> <" translate/rdf-property "> .\n")))))

(defn all-written
  "The check that every statement of the reading became a proposition: none in `:lost`, and
   as many propositions as statements once the cells of a list count as the one value they make."
  [{:keys [triples contexts]} oracle]
  (let [lost (mapcat :lost contexts)
        written (reduce + (map :propositions contexts))
        n (count triples)
        cells (count (filter #(list-cells (:iri (:p %))) triples))
        own (- n cells)]
    {:ok (and (empty? lost) (= own written))
     :oracle oracle
     :expected own
     :got written
     :statements n
     :list-cells cells
     :lost (mapv #(dissoc % :triple) lost)
     :found (str written " of " own " statements written as propositions"
                 (when (pos? cells)
                   (str " (the graph has " n ": the other " cells " are the cells of its lists, each list kept as one ordered value)"))
                 (if (empty? lost)
                   "; none left out"
                   (str "; " (count lost) " left out: "
                        (str/join "; " (for [[[what id] k] (sort-by (comp str key) (frequencies (map (juxt :what :id) lost)))]
                                         (str k " " (subs (str what) 1) " <" id ">")))
                        " (the translator writes a statement only when its predicate is declared a property)")))}))

(defn same-graph
  "The check that the Turtle that comes back is `what` (the name of the graph of the
   reading, for the text), for rdflib."
  [en {:keys [text back]} oracle what]
  (let [r (semantic/isomorphic en {:text (:text back) :format :turtle} {:text text :format :turtle})]
    {:ok (true? (:isomorphic r))
     :oracle oracle
     :only-back (:only-a r)
     :only-source (:only-b r)
     :found (if (:isomorphic r)
              (str "the Turtle that comes back is isomorphic to " what)
              (str "not isomorphic: " (count (:only-b r)) " statements of " what " are missing and "
                   (count (:only-a r)) " came back that it does not have"
                   (when (seq (:only-b r)) (str "; missing: " (str/join " " (:only-b r))))
                   (when (seq (:only-a r)) (str "; added: " (str/join " " (:only-a r))))))}))
