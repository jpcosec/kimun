(ns kimun.sparql.core
  "Read-only SPARQL 1.1 queries (SELECT, ASK, CONSTRUCT, DESCRIBE) executed by
   the semantic adapter (`pyoxigraph`) over the deterministic TriG projection of
   `kimun.graph.db` (`docs/v2/drafts/diseno-modelo-semantico-del-grafo.md`
   §5.7; Principio 8: every answer carries `:looked`)."
  (:require [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.kernel.interface.ref :as ref]
            [kimun.graph.interface.names :as names]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.rdf.interface.iri :as iri]
            [kimun.rdf.interface.turtle :as turtle])
  (:import (java.lang.ref WeakReference)))

(def default-limit
  "Default maximum row count returned by a SPARQL SELECT query."
  1000)

(def ^:private xsd-ns
  "XSD datatype namespace IRI prefix."
  "http://www.w3.org/2001/XMLSchema#")

(def ^:private ref-kinds
  "Reference kinds that render canonically through `kimun.kernel.ref/render`."
  #{:term :anchor :doc :files :generated :proposition :relation :view})

(defn- decode-double
  "Parses XSD double lexical string `lex`."
  [lex]
  (case lex
    "NaN" Double/NaN
    "INF" Double/POSITIVE_INFINITY
    "-INF" Double/NEGATIVE_INFINITY
    (try (Double/parseDouble lex)
         (catch Exception _ {:literal lex :datatype "xsd:double"}))))

(defn- map-term
  "Maps an adapter RDF term (`{:iri}`, `{:bnode}`, `{:literal :datatype :lang}`)
   back to a Kimun value under context IRI map `iris`."
  [iris t]
  (cond
    (contains? t :iri)
    (let [s (:iri t)
          r (iri/iri->ref iris s)]
      (cond
        (= :iri (:kind r)) {:iri s}
        (contains? ref-kinds (:kind r)) (ref/render r)
        :else r))

    (contains? t :bnode)
    {:bnode (:bnode t)}

    (contains? t :literal)
    (let [{:keys [literal datatype lang]} t]
      (cond
        (some? lang) {:literal literal :lang lang}
        (nil? datatype) literal
        (= datatype (str xsd-ns "string")) literal
        (= datatype (iri/vocab "keyword")) (keyword literal)
        (= datatype (str xsd-ns "integer")) (try (Long/parseLong literal)
                                                 (catch Exception _ {:literal literal :datatype "xsd:integer"}))
        (= datatype (str xsd-ns "double")) (decode-double literal)
        (= datatype (str xsd-ns "boolean")) (contains? #{"true" "1"} literal)
        (str/starts-with? datatype xsd-ns) {:literal literal :datatype (str "xsd:" (subs datatype (count xsd-ns)))}
        :else {:literal literal :datatype datatype}))

    :else t))

(defn- included-contexts
  "Sorted list of context strings included in the projection of `db` under `only`."
  [db only]
  (->> (concat (keys (:contexts db))
               (map :context (:propositions db))
               (map :context (vals (:relations db))))
       (remove nil?)
       (map str)
       (filter #(or (nil? only) (contains? only %)))
       distinct
       sort
       vec))

(defn- shown-names
  "Name as answers show it → IRI, of every term, relation and reference of `db`."
  [db iris]
  (let [of-node (fn [node]
                  (when (and (map? node) (not (:iri node)) (not (:proposition node)))
                    (when-let [i (iri/node-iri iris node)]
                      [(if (contains? node :term) (str (:term node)) (ref/endpoint-ref node)) i])))
        of-name (fn [t] [(str t) (iri/node-iri iris {:term (str t)})])]
    (into {}
          (concat (keep of-node (mapcat (juxt :a :b) (:propositions db)))
                  (map of-name (concat (keys (:relations db))
                                       (keys (:types db))
                                       (remove #{"isa"} (map :r (:propositions db)))))))))

(def ^:private token
  "A comment or a string, left as they are, or something between angle brackets."
  #"#[^\n]*|\"(?:\\.|[^\"\\\n])*\"|'(?:\\.|[^'\\\n])*'|<([^<>\n]*)>")

(def ^:private name-like
  "What can only be a name written between angle brackets: no IRI scheme, no operator."
  #"[^\s?$()|&=!{}:#<>\"']+")

(defn- with-iris
  "`text` with every `<name>` kimun shows written as its IRI; `names` answers
   `shown-names` and is only called when `text` has something between angle brackets."
  [text names]
  (let [shown (delay (names))]
    (str/replace text token
                 (fn [[found inside]]
                   (if-not inside
                     found
                     (if-let [i (get @shown inside)]
                       (str "<" i ">")
                       (if (re-matches name-like inside)
                         (let [similar (names/similar inside (keys @shown))]
                           (err/raise :sparql/query-error
                                      (names/and-similar (str "no name " (pr-str inside) " in the graph") similar)
                                      (cond-> {:name inside} (seq similar) (assoc :similar similar))))
                         found)))))))

(defn- lost-what
  "What the projection could not carry to RDF, told by kind and reason: `[{:what
   :reason :count :example}]` of the `:lost` entries of `kimun.rdf.turtle/compile-db`,
   `:example` the id of one of them, the most frequent first."
  [lost]
  (->> (group-by (juxt :what :reason) lost)
       (map (fn [[[what reason] xs]]
              (array-map :what what :reason reason :count (count xs) :example (:id (first xs)))))
       (sort-by (juxt (comp - :count) (comp str :what) (comp str :reason)))
       vec))

(def ^:private last-export
  "The last export made, or nil: `{:db :only :compiled :projected-at :iris :contexts :shown}`.
   `:db` is weak, so keeping the export does not keep a db nobody else holds."
  (atom nil))

(def ^:private export-lock
  "Serializes `export-of`: the service answers queries in parallel, and two of them
   over the same graph must not export it twice."
  (Object.))

(defn- export-of
  "The export of `db` under the contexts `only`: the last one when it was made of this
   very value of `db` (a db is immutable) and the same contexts, else a new one."
  [db only]
  (locking export-lock
    (let [e @last-export]
      (if (and e (identical? db (.get ^WeakReference (:db e))) (= only (:only e)))
        e
        (let [new {:db (WeakReference. db)
                   :only only
                   :compiled (turtle/compile-db db (cond-> {:format :trig} only (assoc :contexts only)))
                   :projected-at (str (java.time.Instant/now))
                   :iris (iri/context-iris db)
                   :contexts (included-contexts db only)
                   :shown (atom nil)}]
          (reset! last-export new)
          new)))))

(defn query
  "Runs read-only SPARQL `sparql-str` (SELECT, ASK, CONSTRUCT, DESCRIBE) over
   the TriG projection of `db` via `SemanticEngine/sparql`.
   A name kimun shows in an answer is asked between angle brackets (`<deskops.readers/uses>`,
   `<Task>`).
   Options:
   - `:contexts`: collection/set of context strings to include (nil = all)
   - `:limit`: positive max row count for SELECT (default 1000)
   - `:engine`: `SemanticEngine` instance (default `(kimun.semantic-engine.process/engine)`)
   The export of the last `db` and contexts asked is kept (`export-of`), so
   `:projected-at` is when the graph was exported, not when it was asked.
   Returns `{:form ... :vars/:rows/:boolean/:triples :looked {...}}` (+ `:truncated true`
   when SELECT rows exceed `:limit`). `:looked` says what was asked: `:lost` how many
   parts of `db` have no RDF rule and are not in the graph the query ran on, and
   `:lost-what` which, by kind and reason (`lost-what`)."
  ([db sparql-str] (query db sparql-str {}))
  ([db sparql-str opts]
   (when-not (and (string? sparql-str) (not (str/blank? sparql-str)))
     (err/raise :sparql/query-error "SPARQL query must be a non-blank string" {:query sparql-str}))
   (let [ctx-opt (:contexts opts)
         only (when (some? ctx-opt) (into #{} (map str) ctx-opt))
         limit (or (:limit opts) default-limit)
         _ (when-not (and (integer? limit) (pos? limit))
             (err/raise :sparql/query-error (str "invalid :limit " (pr-str limit) "; expected positive integer") {:limit limit}))
         en (or (:engine opts) (semantic/engine))
         {:keys [compiled projected-at iris shown] contexts-used :contexts} (export-of db only)
         asked (with-iris sparql-str #(or @shown (reset! shown (shown-names db iris))))
         res (try
               (semantic/sparql en {:text (:text compiled) :format :trig} asked)
               (catch clojure.lang.ExceptionInfo e
                 (let [{:keys [type message]} (ex-data e)]
                   (case type
                     :semantic/read-only (err/raise :sparql/read-only (or message (ex-message e)) {:query sparql-str})
                     :semantic/query-error (err/raise :sparql/query-error (or message (ex-message e)) {:message (or message (ex-message e)) :query sparql-str})
                     (throw e)))))
         form (keyword (:form res))
         looked {:projected-at projected-at
                 :contexts contexts-used
                 :triples (:triples compiled)
                 :engine (:engine res)
                 :lost (count (:lost compiled))
                 :lost-what (lost-what (:lost compiled))}]
     (case form
       :select
       (let [all-rows (vec (:rows res))
             truncated? (> (count all-rows) limit)
             kept (if truncated? (subvec all-rows 0 limit) all-rows)
             mapped-rows (mapv (fn [row]
                                 (into {} (map (fn [[k v]] [(keyword k) (map-term iris v)])) row))
                               kept)]
         (cond-> {:form :select
                  :vars (mapv str (:vars res))
                  :rows mapped-rows
                  :looked looked}
           truncated? (assoc :truncated true)))

       :ask
       {:form :ask
        :boolean (boolean (:boolean res))
        :looked looked}

       (:construct :describe)
       {:form form
        :triples (:triples res)
        :looked looked}

       {:form form
        :result res
        :looked looked}))))
