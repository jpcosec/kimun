(ns kimun.architecture
  "Self-indexing declaration of Kimun namespaces, concentric ring membership,
   internal namespace dependencies, and typed kernel docstrings.")

(relation in-ring "Namespace A belongs to concentric architectural ring B.")
(relation requires-ns "Namespace A depends on internal Kimun namespace B.")

(def-type RingZeroNamespace
  {:kind :ns
   :non-blank? true
   :pattern "^\\(ns kimun\\.kernel\\."})

(def-type KernelDocstring
  {:kind :docstring
   :non-blank? true
   :min-length 15})

(type-of (at "src/kimun/kernel/db.cljc" {:ns "kimun.kernel.db"}) RingZeroNamespace)
(type-of (at "src/kimun/kernel/datalog.cljc" {:ns "kimun.kernel.datalog"}) RingZeroNamespace)
(type-of (at "src/kimun/kernel/db.cljc" {:ns-docstring "kimun.kernel.db"}) KernelDocstring)
(type-of (at "src/kimun/kernel/db.cljc" {:docstring "empty-db"}) KernelDocstring)
(type-of (at "src/kimun/kernel/db.cljc" {:docstring "q"}) KernelDocstring)

(defn ring-of
  "Maps a Kimun namespace string to its concentric ring term symbol."
  [ns-name]
  (cond
    (re-find #"^kimun\.kernel\." ns-name)           'ring.0
    (re-find #"^kimun\.host\." ns-name)             'ring.1
    (re-find #"^kimun\.surface\.markdown\." ns-name) 'ring.2
    (re-find #"^kimun\.engine\." ns-name)           'ring.2
    (re-find #"^kimun\.graph\." ns-name)            'ring.3
    (re-find #"^kimun\.plugins\." ns-name)          'ring.3
    (re-find #"^kimun\.surface\." ns-name)          'ring.3
    (re-find #"^kimun\.cli\." ns-name)              'ring.4
    :else                                            'ring.other))

(reading (files "src/kimun/**/*.cljc")
  (fn [doc]
    (when-let [code (:code doc)]
      (when-let [ns-name (:ns code)]
        (let [ns-sym (symbol ns-name)]
          (in-ring ns-sym (ring-of ns-name))
          (doseq [req (:requires code)]
            (when (re-find #"^kimun\." req)
              (requires-ns ns-sym (symbol req)))))))))
