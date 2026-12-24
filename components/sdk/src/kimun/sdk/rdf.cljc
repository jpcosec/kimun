(ns kimun.sdk.rdf
  "RDF operations of the Kernel SDK: SHACL shapes, RDF export and its check, semantic health, SPARQL, reasoning and vocabulary overlaps."
  (:require [kimun.anchoring.interface.declared :as declared-anchors]
            [kimun.base.interface.err :as err]
            [kimun.host.interface :as host]
            [kimun.languages.interface.languages :as languages]
            [kimun.semantic-engine.interface :as semantic]
            [kimun.reasoner.interface :as reasoner]
            [kimun.shacl.interface :as shacl]
            [kimun.sparql.interface :as sparql]
            [kimun.rdf.interface.turtle :as rdf]
            [kimun.session.interface.session :as session]
            [kimun.vocabulary.interface :as vocabulary]))

(defn- anchor-resolution
  "The resolution of the anchors of `db` as the RDF export takes it (option
   `:anchors`, `kimun.rdf.turtle/resolved-anchors`): their states now
   (`kimun.kernel.anchoring.declared/states` with `languages/default` over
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

(defn fns
  "The `rdf` entries of the SDK map (`kimun.sdk.core/make-sdk-fns`). `ctx` holds the
   project `:root`, `:current-db` (live db thunk), `:read-now`, `:ensure-writable!`,
   `:session-box` and `:repo-files` (project file list thunk)."
  [{:keys [root current-db read-now ensure-writable! session-box repo-files]}]
  (let [_ nil]
    {'validate-shapes
     (fn
       ([] (shacl/validate-shapes host/host (current-db) (semantic/engine) {:read-now read-now :grammar-db (vocabulary/grammar-db)}))
       ([shape-name]
        (shacl/validate-shapes host/host (current-db) (semantic/engine)
                                    {:read-now read-now :shape (when shape-name (str shape-name)) :grammar-db (vocabulary/grammar-db)})))

     'export-rdf
     (fn
       ([] (let [d (current-db)] (select-keys (rdf/compile-db d (rdf-opts d read-now {})) [:format :text :triples :lost])))
       ([opts] (let [d (current-db)] (select-keys (rdf/compile-db d (rdf-opts d read-now opts)) [:format :text :triples :lost]))))

     'export-rdf-check
     (fn
       ([] (let [d (current-db)] (rdf-check d (rdf-opts d read-now {}))))
       ([opts] (let [d (current-db)] (rdf-check d (rdf-opts d read-now opts)))))

     'semantic-health
     (fn [] (semantic/health (semantic/engine)))

     'sparql
     (fn
       ([q] (sparql/query (current-db) q {}))
       ([q opts] (sparql/query (current-db) q (or opts {}))))

     'reason
     (fn
       ([] (let [_ (ensure-writable! "reason")
                 {:keys [ops result]} (reasoner/reason-ops host/host (current-db) (semantic/engine) {:grammar-db (vocabulary/grammar-db)})]
             (when (seq ops) (session/transact! @session-box ops))
             result))
       ([opts] (let [_ (ensure-writable! "reason")
                     {:keys [ops result]} (reasoner/reason-ops host/host (current-db) (semantic/engine) (assoc (or opts {}) :grammar-db (vocabulary/grammar-db)))]
                 (when (seq ops) (session/transact! @session-box ops))
                 result)))

     'vocab-overlaps
     (fn
       ([] (vocabulary/compute-overlaps {}))
       ([opts] (vocabulary/compute-overlaps (or opts {}))))}))
