;; `resources/kimun/vocab/schema.clj` frente a lo que el compilador de hoy escribe desde su fuente.
;;   bb --config <repo>/bb.edn schema-desfasado.clj
(load-file (str (babashka.fs/parent *file*) "/comun.clj"))
(require '[comun :as c] '[clojure.string :as str] '[clojure.set :as set]
         '[kimun.semantic-engine.interface.semantic-engine :as semantic]
         '[kimun.vocabulary.compiler :as compiler])
(let [p "schema" entry (get c/manifest :schema) txt (c/compiled-text p) m (c/ns-meta txt) kn (c/known p)
      triples (:triples (semantic/triples (semantic/engine) (slurp (str c/repo "/" (:file entry))) :turtle))
      out (:source-text (compiler/compile-vocab triples {:prefix p :iri (:iri m) :source (:source m) :source-sha256 (:source-sha256 m)
                                     :url (or (:url entry) (:source m)) :author (or (:by m) (:author entry))
                                     :known-vocabs (:vocabs kn)
                                     :known-relations (into {} (remove (fn [[_ v]] (= p (:prefix v)))) (:relations kn))}))
      a (str/split-lines txt) b (str/split-lines out)]
  (println "lineas versionado" (count a) "recompilado" (count b))
  (println "solo versionado" (count (set/difference (set a) (set b))) "solo recompilado" (count (set/difference (set b) (set a))))
  (doseq [l (take 6 (sort (set/difference (set a) (set b))))] (println "- " (subs l 0 (min 220 (count l)))))
  (doseq [l (take 6 (sort (set/difference (set b) (set a))))] (println "+ " (subs l 0 (min 220 (count l)))))
  (println "mismas lineas, otro orden:" (and (= (set a) (set b)) (not= a b))))
(System/exit 0)
