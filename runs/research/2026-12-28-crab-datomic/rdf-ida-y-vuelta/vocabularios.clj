;; El costo de cada variante del defecto 1 sobre los vocabularios que kimun trae: se recompila
;; cada uno desde su fuente (resources/kimun/vocab/sources/) con las mismas funciones que
;; `kimun vocab compile` y se compara con el `.clj` versionado.
;;
;;   bb --config <repo>/bb.edn vocabularios.clj [PREFIJO…]
(load-file (str (babashka.fs/parent *file*) "/comun.clj"))
(require '[babashka.fs :as fs] '[clojure.set :as set] '[clojure.string :as str]
         '[comun :as c :refer [say]]
         '[kimun.host.interface :as host]
         '[kimun.semantic-engine.interface.semantic-engine :as semantic]
         '[kimun.vocabulary.compiler :as compiler])

(def en (semantic/engine))
(def prefijos (or (seq *command-line-args*)
                  (sort (for [[k v] c/manifest :when (not (:declared v))] (name k)))))

(defn compilar [p triples variantes extra]
  (reset! c/variante variantes)
  (let [entry (get c/manifest (keyword p))
        txt (c/compiled-text p)
        m (c/ns-meta txt)
        kn (c/known p)
        kn (-> kn (update :vocabs merge (:vocabs extra)) (update :relations merge (:relations extra)))]
    (compiler/compile-vocab triples {:prefix p :iri (:iri m)
                                     :source (:source m) :source-sha256 (:source-sha256 m)
                                     :url (or (:url entry) (:source m))
                                     :author (or (:by m) (:author entry))
                                     :known-vocabs (:vocabs kn)
                                     :known-relations (into {} (remove (fn [[_ v]] (= p (:prefix v)))) (:relations kn))})))

(defn lineas [text] (set (remove str/blank? (str/split-lines text))))
(defn clase-de [p own kn]
  (cond (str/starts-with? p own) "propio"
        (some #(str/starts-with? p %) (keys (:vocabs kn))) "de un vocabulario que kimun trae"
        :else "de un espacio de nombres que kimun no trae"))

(say "| vocabulario | tripletas | proposiciones hoy | igual al .clj versionado | perdidas hoy | por predicado sin declarar: propio / de vocabulario que kimun trae / de fuera | 1a: proposiciones nuevas, relaciones nuevas, líneas que cambian | 1b: proposiciones nuevas, contextos nuevos, perdidas que quedan |")
(say "|---|---|---|---|---|---|---|---|")
(def totales (atom {:triples 0 :props 0 :lost 0 :propio 0 :traido 0 :fuera 0 :a-props 0 :a-rels 0 :a-cambian 0 :b-props 0 :b-ctx 0 :b-quedan 0}))
(def detalle (atom []))
(doseq [p prefijos]
  (let [entry (get c/manifest (keyword p))
        fmt (or (:format entry) :turtle)
        triples (:triples (semantic/triples en (slurp (str c/repo "/" (:file entry))) fmt))
        own (:iri (c/ns-meta (c/compiled-text p)))
        kn (c/known p)
        hoy (compilar p triples #{} nil)
        igual? (= (:source-text hoy) (c/compiled-text p))
        undecl (filter #(= :external-undeclared-predicate (:what %)) (:lost hoy))
        por-clase (frequencies (map #(clase-de (:id %) own kn) undecl))
        a (compilar p triples #{:1a} nil)
        stubs (c/stubs-for triples own kn)
        b (compilar p triples #{:1b} stubs)
        nuevas (fn [x] (count (set/difference (lineas (:source-text x)) (lineas (:source-text hoy)))))
        quitadas (fn [x] (count (set/difference (lineas (:source-text hoy)) (lineas (:source-text x)))))]
    (swap! detalle into (for [[[id cl] n] (sort-by key (frequencies (map (juxt :id #(clase-de (:id %) own kn)) undecl)))] [p id cl n]))
    (swap! totales #(merge-with + % {:triples (count triples) :props (:propositions hoy) :lost (count (:lost hoy))
                                     :propio (get por-clase "propio" 0) :traido (get por-clase "de un vocabulario que kimun trae" 0)
                                     :fuera (get por-clase "de un espacio de nombres que kimun no trae" 0)
                                     :a-props (- (:propositions a) (:propositions hoy)) :a-rels (- (count (:relations a)) (count (:relations hoy)))
                                     :a-cambian (quitadas a)
                                     :b-props (- (:propositions b) (:propositions hoy)) :b-ctx (count (:sources stubs)) :b-quedan (count (:lost b))}))
    (say (str "| `" p "` | " (count triples) " | " (:propositions hoy) " | " (if igual? "sí" "**no**") " | "
              (count (:lost hoy)) " " (pr-str (into (sorted-map) (frequencies (map (comp name :what) (:lost hoy))))) " | "
              (get por-clase "propio" 0) " / " (get por-clase "de un vocabulario que kimun trae" 0) " / " (get por-clase "de un espacio de nombres que kimun no trae" 0) " | "
              (- (:propositions a) (:propositions hoy)) ", " (- (count (:relations a)) (count (:relations hoy))) ", " (quitadas a) " | "
              (- (:propositions b) (:propositions hoy)) ", " (count (:sources stubs)) ", " (count (:lost b)) " |"))))
(say "| **total** |" (pr-str @totales) "|")
(say)
(say "predicados sin declarar, uno por línea: vocabulario · predicado · de dónde es · tripletas perdidas")
(doseq [[p id cl n] @detalle] (say (str "  " p " · " id " · " cl " · " n)))
(System/exit 0)
