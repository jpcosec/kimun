(ns kimun.shacl.sdk
  "SDK functions that judge the session against its shapes and types."
  (:require [babashka.fs :as fs]
            [clojure.string :as str]
            [kimun.kernel.interface.err :as err]
            [kimun.graph.interface.db :as db]
            [kimun.graph.interface.hierarchy :as hierarchy]
            [kimun.host.interface :as host]
            [kimun.semantic-engine.interface.semantic-engine :as semantic]
            [kimun.session.interface.session :as session]
            [kimun.shacl.interface.shacl :as shacl]
            [kimun.typing.interface.typing :as typing]
            [kimun.vocabulary.interface.vocabulary :as grammar]
            [kimun.project-files.interface.project-files :as sdk-files]))

(defn- term-of [n] (when (and (map? n) (contains? n :term)) (str (:term n))))

(defn- local [r] (last (str/split (str r) #"/")))

(defn- type-rel? [r]
  (or (contains? #{"vocab.rdf/type" "rdf/type"} (str r)) (= "isa" (local r))))

(defn operational-value-in
  "G's operational value of proposition `prop` (decision D-G, owner 2026-12-15:
   a derived index per (fact, context), never asserted, expressed with SHACL):
   `{:value :true|:false|:unknown :results [...] :shapes [...] :context c}`.

   A shape covers the fact `(R A B)` when it is declared in context `c` (default
   the fact's own), targets A (`sh:targetNode A`, or `sh:targetClass` of a type
   of A or of one of its ancestors) and has an `sh:property` whose `sh:path` is
   R. `report` is a `validate-shapes` answer: any `sh:Violation` with focus A
   and path R makes it `:false`; Warning/Info results are returned but do not;
   covered without violations is `:true`; no covering shape is `:unknown`
   (RDF's open world). Pure: reads `db`, writes nothing."
  [db prop report & {:keys [context]}]
  (let [props (:propositions db)
        A (term-of (:a prop))
        R (str (:r prop))
        ctx (str (or context (:context prop)))
        hidx (hierarchy/db-index db)
        a-types (into #{} (comp (filter #(and (type-rel? (:r %)) (= A (term-of (:a %)))))
                                (keep #(term-of (:b %))))
                      props)
        a-classes (into a-types (mapcat #(hierarchy/ancestors hidx %)) a-types)
        in-ctx (filterv #(= ctx (str (:context %))) props)
        objs (fn [r s] (into #{} (comp (filter #(and (= r (str (:r %))) (= s (term-of (:a %)))))
                                       (keep #(term-of (:b %))))
                             in-ctx))
        shapes (into #{} (comp (filter #(and (= "vocab.sh/NodeShape" (term-of (:b %))) (type-rel? (:r %))))
                               (keep #(term-of (:a %))))
                     in-ctx)
        covering (vec (sort (for [S shapes
                                  :when (or (contains? (objs "vocab.sh/targetNode" S) A)
                                            (some a-classes (objs "vocab.sh/targetClass" S)))
                                  :when (some #(contains? (objs "vocab.sh/path" %) R)
                                              (objs "vocab.sh/property" S))]
                              S)))
        results (filterv #(and (= A (str (:focus %))) (= R (str (:path %)))
                               (or (empty? covering) (contains? (set covering) (str (:source-shape %)))))
                         (:results report))
        violated? (some #(= "sh:Violation" (str (:severity %))) results)]
    {:value (cond (empty? covering) :unknown
                  violated? :false
                  :else :true)
     :results results
     :shapes covering
     :context ctx}))

(def ^:private catalog
  [{:name "check-types"
    :signature "(check-types)"
    :category "typing"
    :read-only true
    :doc "Validate all universal type bindings across Markdown docs, sections, spans, code defs, and docstrings."
    :example "(check-types)"}
   {:name "type-report"
    :signature "(type-report)"
    :category "types"
    :read-only true
    :doc "The universal types of the live session in one answer: {:types (registered types) :bindings (typed nodes) :validation (the check-types result)}."
    :example "(type-report)"}
   {:name "operational-value"
    :signature "(operational-value prop-id) | (operational-value prop-id {:context c})"
    :category "query"
    :read-only true
    :doc "G's operational value of a fact (D-G, 2026-12-15): a SHACL-derived index, never asserted. :true when a shape of the context covers (R A B) (targets A, has sh:property with sh:path R) and pySHACL reports no sh:Violation on it; :false with any violation; :unknown when no shape covers it. Answers {:value :results :shapes :context}. :context chooses the shapes, not the facts: they are judged with the facts of every context together, so :context \"qa\" in the answer names whose shapes judged, not a judgement inside qa. `kimun eval` exits 0 with :value :false: the verdict is the value; `kimun check NAME --context C` exits 3 on it."
    :example "(operational-value \"prop:0d19…\")"}
   {:name "validate-shapes"
    :signature "(validate-shapes) | (validate-shapes shape-name)"
    :category "semantic"
    :read-only true
    :doc "Validate the live session's def-type and direct sh:NodeShape constraints against resolved anchors and targets using pySHACL via the semantic adapter, returning {:engine :conforms :results [{:type \"sh:ValidationResult\" :focus :path :value :severity :source-shape :constraint :message}]}. Every shape is judged with the facts of all contexts together. `kimun eval` exits 0 with :conforms false: eval exits by whether the form ran and the verdict is the value, which plugins, guards and doctor read; a command that exits 3 on a violation: `kimun check NAME --context C` (one term) or `kimun doctor` (the project)."
    :example "(validate-shapes)"}])

(defn- fns
  "The functions of the `shapes` group over the session context."
  [{:keys [root session-box]}]
  (let [read-now (sdk-files/project-reader root)
        current-db #(session/box-db session-box)
        shacl-opts (fn [] {:read-now read-now :paths (sdk-files/repo-file-list root) :grammar-db (grammar/grammar-db)})]
      {'validate-shapes
       (fn
         ([] (shacl/validate-shapes host/host (current-db) (semantic/engine) (shacl-opts)))
         ([shape-name]
          (shacl/validate-shapes host/host (current-db) (semantic/engine)
                                      (assoc (shacl-opts) :shape (when shape-name (str shape-name))))))

       'operational-value
       (let [ov (fn [prop-id opts]
                  (let [db (current-db)
                        raw (str prop-id)
                        id (if (str/starts-with? raw "prop:") (subs raw 5) raw)
                        p (first (filter #(= id (:id %)) (:propositions db)))]
                    (when-not p
                      (err/raise :query/unknown-proposition (str "no proposition with id " id) {:id id}))
                    (when-not (fs/exists? (semantic/python-path))
                      (err/raise :semantic/unavailable "the operational value needs the SHACL engine; create it with `bb semantic-env`" {}))
                    (operational-value-in db p
                                          (shacl/validate-shapes host/host db (semantic/engine)
                                                                      (shacl-opts))
                                          :context (:context opts))))]
         (fn
           ([prop-id] (ov prop-id {}))
           ([prop-id opts] (ov prop-id (or opts {})))))

       'check-types
       (fn []
         (let [db (current-db)
               base (typing/validate host/host db (shacl-opts))]
           (if (fs/exists? (semantic/python-path))
             (assoc base :shacl (shacl/validate-shapes host/host db (semantic/engine) (shacl-opts)))
             base)))

       'type-report
       (fn []
         (let [db (current-db)
               base (typing/validate host/host db (shacl-opts))
               val-res (if (fs/exists? (semantic/python-path))
                         (assoc base :shacl (shacl/validate-shapes host/host db (semantic/engine) (shacl-opts)))
                         base)]
           {:types (db/types db)
            :bindings (db/typed-nodes db)
            :validation val-res}))}))

(def group
  "The `shapes` functions of the SDK: `{:name :catalog :fns}`."
  {:name "shapes"
   :catalog catalog
   :fns fns})
