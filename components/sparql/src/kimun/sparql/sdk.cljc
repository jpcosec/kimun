(ns kimun.sparql.sdk
  "SDK functions over the RDF projection of the session: SPARQL, export and its check."
  (:require [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.kernel.interface.err :as err]
            [kimun.host.interface :as host]
            [kimun.languages.interface.languages :as languages]
            [kimun.rdf.interface.turtle :as rdf]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.sparql.interface.sparql :as sparql]
            [kimun.project-files.interface.project-files :as sdk-files]))

(defn- anchor-resolution
  "The resolution of the anchors of `db` as the RDF export takes it (option
   `:anchors`, `kimun.rdf.turtle/resolved-anchors`): their states now
   (`kimun.anchoring.declared/states` with `languages/default` over
   `read-now`) and the text of their files. A declaration whose locator does
   not read leaves every anchor without selectors (the export lists them in
   `:lost`) instead of failing the export."
  [db read-now]
  (let [ps (filterv (fn [p] (some #(and (map? %) (:anchor %)) [(:a p) (:b p)])) (:propositions db))
        rows (err/rescue-any (fn [_] [])
                             (declared-anchors/states host/host ps {:read-now read-now :languages languages/default}))
        texts (into {} (for [path (distinct (keep (comp :path :anchor) rows))
                             :let [t (read-now path)]
                             :when t]
                         [path t]))]
    (rdf/resolved-anchors rows texts)))

(defn- rdf-opts
  "The options of `kimun.rdf.turtle/compile-db` from SDK `opts`: `:format`
   as a keyword (a string from JSON clients too), `:contexts` as a set, and
   `:anchors` the resolution of the anchors of `db` over `read-now`
   (`anchor-resolution`), so each one carries its Web Annotation selectors."
  [db read-now opts]
  (cond-> {:anchors (anchor-resolution db read-now)}
    (:format opts) (assoc :format (keyword (name (:format opts))))
    (some? (:contexts opts)) (assoc :contexts (set (map str (:contexts opts))))))

(defn- rdf-check
  "Compiles `db` with `opts` to Turtle/TriG and to N-Quads and compares both in
   the semantic engine: `{:isomorphic :triples :only-turtle :only-reference :lost}`."
  [db opts]
  (let [out (rdf/compile-db db opts)
        ref-out (rdf/compile-nquads db opts)
        r (semantic/isomorphic (semantic/engine)
                                 {:text (:text out) :format (:format out)}
                                 {:text (:text ref-out) :format :nquads})]
    {:isomorphic (:isomorphic r)
     :triples (:triples out)
     :only-turtle (:only-a r)
     :only-reference (:only-b r)
     :lost (:lost out)}))

(def ^:private lines-counted
  "How the lines of an anchor are counted in the document `export-rdf` writes."
  "in the document, `line=S,E` of an oa:FragmentSelector is RFC 5147: positions between lines counted from 0, E where the next line begins, so line=6,7 is the seventh line alone. (backing) and `kimun declare about` count the lines themselves from 1 with the last one included: that same line is :lines [7 7]")

(def ^:private catalog
  [{:name "export-rdf"
    :signature "(export-rdf) | (export-rdf {:format :turtle|:trig :contexts [ctx ...]})"
    :category "semantic"
    :read-only true
    :doc "Compile the session to Turtle (default) or TriG with the public, deterministic rules of kimun.rdf.turtle/rules (same bytes for the same session): each proposition (R A B) a triple in the named graph urn:kimun:context:<context>; type-of rdf:type; relation rdf:Property with rdfs:comment; its provenance by reification in urn:kimun:context:kimun.provenance (kimun:how, prov:wasAttributedTo the author, prov:wasGeneratedBy a reading when :observed, prov:wasRevisionOf for :replaces); typed literals as XSD; each anchor (at path locator) of a part of a file an oa:SpecificResource with oa:hasSource its file and, when it resolves now, an oa:TextQuoteSelector (oa:exact, the full text of its lines) and an oa:FragmentSelector (rdf:value line=s,e, RFC 5147). :contexts keeps only those contexts. What has no rule is listed in :lost as {:what :id :reason}; Turtle joins the graphs and says so in :lost. Returns {:format :text :triples :lost :lines-counted}; :lines-counted says how line=s,e counts (positions from 0, e where the next line begins: line=6,7 is what backing calls :lines [7 7]). The document alone, to keep it in a file: `kimun graph export --rdf trig --context C --format text > FILE`."
    :example "(export-rdf {:format :trig})"}
   {:name "export-rdf-check"
    :signature "(export-rdf-check) | (export-rdf-check {:format :turtle|:trig :contexts [ctx ...]})"
    :category "semantic"
    :read-only true
    :doc "Compile the session as export-rdf and as plain N-Quads (kimun.rdf.turtle/compile-nquads), read both in the semantic adapter (rdflib) and compare them graph by graph by isomorphism. Returns {:isomorphic bool :triples n :only-turtle [N-Quads lines only in the Turtle/TriG] :only-reference [lines only in the N-Quads] :lost}. Fails with semantic/unavailable (run `bb semantic-env`), semantic/timeout, semantic/process-died or semantic/parse-error."
    :example "(export-rdf-check {:format :trig})"}
   {:name "sparql"
    :signature "(sparql query) | (sparql query {:contexts #{...} :limit 1000})"
    :category "semantic"
    :read-only true
    :doc "Run a read-only SPARQL query (SELECT, ASK, CONSTRUCT, DESCRIBE) via pyoxigraph over the deterministic TriG projection of the live session. Returns {:form :vars/:rows/:boolean/:triples :looked {:projected-at :contexts :triples :engine :lost :lost-what}} (+ :truncated true when SELECT rows exceed :limit, default 1000). :lost counts the parts of the session that have no RDF rule, so the query did not see them, and :lost-what says which: [{:what :reason :count :example}] by kind and reason, :example the id of one; every one of them: (:lost (export-rdf {:format :trig})). A name an answer shows is asked between angle brackets (<ctx/relation>, <Term>); one the graph does not have fails with look-alikes. Rejects updates with sparql/read-only and syntax errors with sparql/query-error."
    :example "(sparql \"SELECT ?a ?b WHERE { ?a ?r ?b } LIMIT 5\")"}])

(defn- fns
  "The functions of the `sparql` group over the session context."
  [{:keys [root session-box]}]
  (let [read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)]
      {'sparql
       (fn
         ([q] (sparql/query (current-db) q {}))
         ([q opts] (sparql/query (current-db) q (or opts {}))))

       'export-rdf
       (let [told (fn [opts]
                    (let [d (current-db)]
                      (assoc (select-keys (rdf/compile-db d (rdf-opts d read-now opts)) [:format :text :triples :lost])
                             :lines-counted lines-counted)))]
         (fn
           ([] (told {}))
           ([opts] (told opts))))

       'export-rdf-check
       (fn
         ([] (let [d (current-db)] (rdf-check d (rdf-opts d read-now {}))))
         ([opts] (let [d (current-db)] (rdf-check d (rdf-opts d read-now opts)))))}))

(def group
  "The `sparql` functions of the SDK: `{:name :catalog :fns}`."
  {:name "sparql"
   :catalog catalog
   :fns fns})
