(ns kimun.language-battery.translate
  "From RDF to the statements of kimun's graph and back, with what kimun already has: the
   reference implementations read the text, the vocabulary compiler (`kimun vocab compile`)
   writes each graph as a context of propositions and lists what it cannot write in `:lost`,
   a session reads those declarations, and the RDF export writes them again."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.rdf.interface.iri :as iri]
            [kimun.rdf.interface.turtle :as turtle]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.vocabulary.interface.vocabulary :as vocabulary]))

(def rdf-property
  "The IRI of rdf:Property, the class the vocabulary compiler takes a predicate from."
  "http://www.w3.org/1999/02/22-rdf-syntax-ns#Property")

(def rdf-type
  "The IRI of rdf:type."
  "http://www.w3.org/1999/02/22-rdf-syntax-ns#type")

(defn resource-text
  "The text of file `path` of the battery (under `kimun/battery/` in the resources)."
  [path]
  (if-let [u (io/resource (str "kimun/battery/" path))]
    (slurp u)
    (throw (ex-info (str "the battery has no file " path) {:type :battery/missing-file :path path}))))

(defn dataset-quads
  "The statements of the TriG `text`, read by pyoxigraph: `[{:g graph-iri :s T :p T :o T}]`
   with T as `kimun.semantic-engine.engine/triples` gives a term. Only named graphs."
  [en text]
  (->> (:rows (semantic/sparql en {:text text :format :trig}
                               "SELECT ?g ?s ?p ?o WHERE { GRAPH ?g { ?s ?p ?o } }"))
       (mapv (fn [{:keys [g s p o]}] {:g (:iri g) :s s :p p :o o}))))

(defn graph-triples
  "The statements of the Turtle `text`, read by rdflib, as one graph without a name."
  [en text]
  (mapv #(assoc % :g nil) (:triples (semantic/triples en text :turtle))))

(defn- nt
  "Term `t` of a statement in N-Triples."
  [t]
  (cond
    (:iri t) (str "<" (:iri t) ">")
    (:bnode t) (str "_:b" (:bnode t))
    :else (turtle/nt-term (cond-> {:lex (:literal t)}
                            (:lang t) (assoc :lang (:lang t))
                            (and (:datatype t) (not (:lang t))) (assoc :datatype (:datatype t))))))

(defn n-triples
  "`statements` as N-Triples text, their graphs left aside."
  [statements]
  (str/join (map (fn [{:keys [s p o]}] (str (nt s) " " (nt p) " " (nt o) " .\n")) statements)))

(defn- bundled
  "`{:vocabs {namespace-iri prefix} :relations {iri {:prefix :local :kind}}}` of the
   vocabularies `prefixes` kimun bundles: what the compiler may name besides the case."
  [prefixes]
  (reduce (fn [acc p]
            (let [text (slurp (io/resource (str "kimun/vocab/" p ".clj")))
                  ns-iri (:iri (first (filter map? (edn/read-string text))))]
              (-> acc
                  (assoc-in [:vocabs ns-iri] p)
                  (update :relations merge (vocabulary/read-declared-relations text)))))
          {:vocabs {} :relations {}}
          prefixes))

(defn- context-prefix
  "The name of the context of the graph `g`: the last part of its IRI, or `fallback`."
  [g fallback]
  (or (when g (not-empty (str/replace (last (str/split g #"[/#]")) #"[^A-Za-z0-9_-]" "")))
      fallback))

(defn ->propositions
  "Writes `statements` (of `dataset-quads` or `graph-triples`) as declarations of kimun, one
   context per graph, with the vocabulary compiler. `how`: `:namespace` the namespace of the
   names of the case, `:vocabularies` the bundled ones it uses and `:prefix` the name of the
   context of a graph without a name. `[{:graph :context :statements n :propositions n
   :lost [...] :text declarations}]`, by graph."
  [statements {:keys [namespace vocabularies prefix]}]
  (let [{:keys [vocabs relations]} (bundled vocabularies)]
    (vec (for [[g ts] (sort-by (comp str key) (group-by :g statements))
               :let [c (vocabulary/compile-vocab (mapv #(select-keys % [:s :p :o]) ts)
                                                 {:prefix (context-prefix g prefix)
                                                  :iri namespace
                                                  :known-vocabs vocabs
                                                  :known-relations relations})]]
           {:graph g
            :context (:ns c)
            :statements (count ts)
            :propositions (:propositions c)
            :lost (:lost c)
            :text (:source-text c)}))))

(defn read-db
  "The db of a session that read the declarations of `contexts` (of `->propositions`) and
   the bundled vocabularies they require."
  [contexts]
  (let [sources (->> contexts
                     (mapcat #(vocabulary/vocab-sources (str (:context %) ".clj") (:text %)))
                     (reduce (fn [acc s] (if (some #(= (:file s) (:file %)) acc) acc (conj acc s))) []))
        sess (session/open {:sources sources})]
    (try
      (:db (session/snapshot sess))
      (finally (session/close! sess)))))

(defn export
  "What kimun's RDF export writes for the `contexts` (names) of `db`, in `fmt` (`:trig` or
   `:turtle`), without the provenance and the descriptions kimun adds of its own:
   `{:text :triples :lost}`."
  [db contexts fmt]
  (turtle/compile-db db {:contexts (set contexts) :format fmt :provenance? false :relation-meta? false}))

(defn statement-iris
  "`[subject predicate object]` of proposition `p` of `db` as the IRIs the export gives
   them, nil where it has none (a literal)."
  [db p]
  (let [iris (iri/context-iris db)]
    [(iri/node-iri iris (:a p)) (iri/node-iri iris {:term (:r p)}) (iri/node-iri iris (:b p))]))

(defn names-by-iri
  "IRI → the set of names kimun gives it, over the terms of the propositions of `contexts`."
  [db contexts]
  (let [iris (iri/context-iris db)
        in? (set contexts)]
    (reduce (fn [acc node]
              (if (and (map? node) (contains? node :term) (not (:iri node)))
                (update acc (iri/node-iri iris node) (fnil conj #{}) (str (:term node)))
                acc))
            {}
            (mapcat (juxt :a :b) (filter #(in? (:context %)) (:propositions db))))))
