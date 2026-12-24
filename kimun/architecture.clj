(ns kimun.architecture
  "Self-indexing declaration of Kimun namespaces, module membership,
   internal namespace dependencies, and typed kernel docstrings.")

(relation in-ring "Namespace A belongs to architectural module B (kernel.<module>, lib.<name>, legacy, ops, face).")
(relation requires-ns "Namespace A depends on internal Kimun namespace B.")

(def-type RingZeroNamespace
  {:kind :ns
   :non-blank? true
   :pattern "^\\(ns kimun\\.(base|ports|graph|query|trees|anchoring|projection|support|action|specir-core)\\."})

(def-type KernelDocstring
  {:kind :docstring
   :non-blank? true
   :min-length 15})

(type-of (at "components/graph/src/kimun/graph/db.cljc" {:ns "kimun.graph.db"}) RingZeroNamespace)
(type-of (at "components/query/src/kimun/query/datalog.cljc" {:ns "kimun.query.datalog"}) RingZeroNamespace)
(type-of (at "components/graph/src/kimun/graph/db.cljc" {:ns-docstring "kimun.graph.db"}) KernelDocstring)
(type-of (at "components/graph/src/kimun/graph/db.cljc" {:docstring "empty-db"}) KernelDocstring)
(type-of (at "components/graph/src/kimun/graph/db.cljc" {:docstring "q"}) KernelDocstring)

(defn ring-of
  "Maps a Kimun namespace string to its module term symbol: `kernel.<module>`,
   `lib.<name>`, `legacy`, `ops` or `face` (the module rules of check_rings)."
  [ns-name]
  (if-let [[_ kind sub] (re-find #"^kimun\.(kernel|lib)\.([a-z0-9\-]+)(?:\.|$)" ns-name)]
    (symbol (str kind "." sub))
    (if-let [[_ comp] (re-find #"^kimun\.(base|ports|graph|query|trees|anchoring|projection|support|action|specir-core)(?:\.|$)" ns-name)]
      (symbol (str "kernel." comp))
      (if-let [[_ lib-comp] (re-find #"^kimun\.(declare|session|models|links|analysis|notation|typing|views|markdown|clojure|code|yaml|languages|rdf|pkg|scxml|pdf|test-util)(?:\.|$)" ns-name)]
        (symbol (str "lib." lib-comp))
        (if-let [[_ kind] (re-find #"^kimun\.(legacy|ops|capabilities|workspace-io|runtime|detector|doctor|face|cli|http|mcp|errors|out|code-mode)\." ns-name)]
          (symbol (if (#{"ops" "capabilities" "workspace-io" "runtime" "detector" "doctor"} kind) "ops" "face"))
          'module.other)))))

(reading (files "bases/*/src/**/*.cljc")
  (fn [doc]
    (when-let [code (:code doc)]
      (when-let [ns-name (:ns code)]
        (let [ns-sym (symbol ns-name)]
          (in-ring ns-sym (ring-of ns-name))
          (doseq [req (:requires code)]
            (when (re-find #"^kimun\." req)
              (requires-ns ns-sym (symbol req)))))))))


(reading (files "components/*/src/**/*.cljc")
  (fn [doc]
    (when-let [code (:code doc)]
      (when-let [ns-name (:ns code)]
        (let [ns-sym (symbol ns-name)]
          (in-ring ns-sym (ring-of ns-name))
          (doseq [req (:requires code)]
            (when (re-find #"^kimun\." req)
              (requires-ns ns-sym (symbol req)))))))))
