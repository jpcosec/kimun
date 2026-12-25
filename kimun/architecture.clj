(ns kimun.architecture
  "Self-indexing declaration of Kimun namespaces, brick membership,
   internal namespace dependencies, and typed kernel docstrings.")

(relation in-brick "Namespace A belongs to brick B (a component or a base).")
(relation requires-ns "Namespace A depends on internal Kimun namespace B.")

(def-type PureNamespace
  {:kind :ns
   :non-blank? true
   :pattern "^\\(ns kimun\\.(base|ports|graph|query|trees|anchoring|projection|support|action|specir-core)\\."})

(def-type KernelDocstring
  {:kind :docstring
   :non-blank? true
   :min-length 15})

(type-of (at "components/graph/src/kimun/graph/db.cljc" {:ns "kimun.graph.db"}) PureNamespace)
(type-of (at "components/datom-mapping/src/kimun/datom_mapping/datalog.cljc" {:ns "kimun.datom-mapping.datalog"}) PureNamespace)
(type-of (at "components/graph/src/kimun/graph/db.cljc" {:ns-docstring "kimun.graph.db"}) KernelDocstring)
(type-of (at "components/graph/src/kimun/graph/db.cljc" {:docstring "empty-db"}) KernelDocstring)
(type-of (at "components/graph/src/kimun/graph/db.cljc" {:docstring "q"}) KernelDocstring)

(defn brick-of
  "The brick of a Kimun namespace: its second segment (`kimun.graph.db` -> `graph`)."
  [ns-name]
  (symbol (second (re-find #"^kimun\.([a-z0-9\-]+)\." ns-name))))

(reading (files "bases/*/src/**/*.cljc")
  (fn [doc]
    (when-let [code (:code doc)]
      (when-let [ns-name (:ns code)]
        (let [ns-sym (symbol ns-name)]
          (in-brick ns-sym (brick-of ns-name))
          (doseq [req (:requires code)]
            (when (re-find #"^kimun\." req)
              (requires-ns ns-sym (symbol req)))))))))


(reading (files "components/*/src/**/*.cljc")
  (fn [doc]
    (when-let [code (:code doc)]
      (when-let [ns-name (:ns code)]
        (let [ns-sym (symbol ns-name)]
          (in-brick ns-sym (brick-of ns-name))
          (doseq [req (:requires code)]
            (when (re-find #"^kimun\." req)
              (requires-ns ns-sym (symbol req)))))))))
