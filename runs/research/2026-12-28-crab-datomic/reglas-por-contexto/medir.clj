;; D9: qué hechos ve una regla declarada en un contexto. Mide las opciones sin tocar el producto:
;; abre el proyecto en memoria, toma el db de la sesión y llama a las mismas funciones que
;; `validate-shapes` (kimun.shacl.core/data-graph, shapes-graph, semantic/validate) con el db
;; recortado a los contextos que cada opción deja ver.
;;
;;   bb --config <repo>/bb.edn medir.clj PROYECTO [--ov RELACION] [--c-formas FILE.ttl] [--muestra N] [--volcar DIR]
;; (con candado y tope de memoria: docs/operacion-agentes.md). `--volcar` escribe los Turtle de la opción c.
;; «focos» cuenta los miembros declarados de las clases objetivo de las formas de C entre los datos visibles
;; (sin subclases): con 0, la forma no tiene a quién juzgar y conforma en vacío.
;;
;; Variantes, por cada contexto C que declara formas (los datos que ve la validación de C):
;;   hoy        todos los contextos (lo que hace el código hoy)
;;   a          solo C
;;   a+vocab    C y los vocabularios que kimun trae (contextos declarados en resources/kimun/vocab/)
;;   b-directo  C y los contextos que el `ns` de C requiere
;;   b          C y el cierre transitivo de sus `:require`
;;   b+jer      b y `kimun.hierarchy` (los subClassOf que kimun calcula de los nombres con punto)
;; y, girando la pregunta (una corrida por contexto evaluado D, no por contexto de la forma):
;;   b2         en D valen las formas y los hechos de D y del cierre de sus `:require`
;;              (una forma de un paquete juzga a quien lo requiere)
;; y dos corridas con el contexto de cada hecho visible (opción c):
;;   c-datos    todas las formas, los datos de hoy más la reificación (rdf:Statement con kimun:context)
;;   c-formas   las formas de FILE.ttl (escritas a mano, filtran por contexto) sobre esos datos
(require '[babashka.fs :as fs]
         '[clojure.edn :as edn]
         '[clojure.set :as set]
         '[clojure.string :as str]
         '[kimun.host.interface :as host]
         '[kimun.project-files.interface.project-files :as files]
         '[kimun.project-session.interface :as ps]
         '[kimun.rdf.interface.iri :as iri]
         '[kimun.rdf.interface.turtle :as turtle]
         '[kimun.semantic-engine.interface.semantic-engine :as semantic]
         '[kimun.session.interface.session :as session]
         '[kimun.shacl.core :as core]
         '[kimun.shacl.sdk :as shacl-sdk]
         '[kimun.vocabulary.interface.vocabulary :as grammar])

(def args *command-line-args*)
(def proyecto (str (fs/canonicalize (first args))))
(defn opt [k] (second (drop-while #(not= k %) args)))
(def repo (str (fs/canonicalize (fs/path (fs/parent *file*) "../../../.."))))

(defn say [& xs] (apply println xs) (flush))

;; ------------------------------------------------------------ los `:require` de cada contexto

(defn ns-requires
  "`[contexto #{contextos requeridos}]` del `(ns …)` con que empieza `text`, o nil."
  [text]
  (let [form (try (edn/read-string {:default (fn [_ v] v)} text) (catch Exception _ nil))]
    (when (and (seq? form) (= 'ns (first form)))
      [(str (second form))
       (into #{} (comp (filter #(and (seq? %) (= :require (first %))))
                       (mapcat rest)
                       (map #(str (if (vector? %) (first %) %))))
             (drop 2 form))])))

(defn requires-map
  "Contexto -> contextos que su `ns` requiere, de las fuentes del proyecto y de los vocabularios."
  [root]
  (let [texts (concat (map :text (ps/project-sources root))
                      (map (comp slurp str) (fs/glob (fs/path repo "resources/kimun/vocab") "*.clj")))]
    (reduce (fn [m [c rs]] (update m c (fnil into #{}) rs)) {} (keep ns-requires texts))))

(defn closure [reqs c]
  (loop [seen #{} todo [c]]
    (if-let [x (peek todo)]
      (if (seen x) (recur seen (pop todo)) (recur (conj seen x) (into (pop todo) (get reqs x))))
      seen)))

;; ------------------------------------------------------------ recortar y validar

(defn restrict
  "`db` con solo lo que vive en los contextos `ctxs` (nil: todo)."
  [db ctxs]
  (if (nil? ctxs)
    db
    (let [in? #(contains? ctxs (str (:context %)))]
      (-> db
          (update :propositions #(filterv in? %))
          (update :types #(into {} (filter (comp in? val)) %))
          (update :type-bindings #(into {} (filter (comp in? val)) %))))))

(defn shape-contexts [db]
  (sort (into (set (map (comp str :context val) (:types db)))
              (comp (filter #(and (#{"isa" "rdf/type" "vocab.rdf/type"} (:r %)) (= {:term "vocab.sh/NodeShape"} (:b %))))
                    (map (comp str :context)))
              (:propositions db))))

(defn focos
  "Cuántos nodos de `data-db` son miembros declarados de una clase objetivo de las formas de `shapes-db`."
  [shapes-db data-db]
  (let [class-rel #{"isa" "rdf/type" "vocab.rdf/type"}
        targets (into (set (keys (:types shapes-db)))
                      (comp (filter #(= "vocab.sh/targetClass" (:r %))) (keep #(get-in % [:b :term])))
                      (:propositions shapes-db))
        nodes (into #{} (comp (filter #(= "vocab.sh/targetNode" (:r %))) (map :b)) (:propositions shapes-db))]
    (count (into (into nodes (comp (filter #(and (class-rel (:r %)) (contains? targets (get-in % [:b :term])))) (map :a))
                       (:propositions data-db))
                 (comp (filter #(contains? targets (:type %))) (map :target))
                 (vals (:type-bindings data-db))))))

(def decode-n3 @#'core/decode-n3)

(defn run-validation [iris data-ttl shapes-ttl]
  (let [res (semantic/validate (semantic/engine) {:text data-ttl :format :turtle} {:text shapes-ttl :format :turtle})]
    (mapv (fn [r] {:focus (decode-n3 iris (:focus r)) :path (decode-n3 iris (:path r))
                   :value (decode-n3 iris (:value r)) :severity (decode-n3 iris (:severity r))
                   :source-shape (decode-n3 iris (:source_shape r))
                   :constraint (decode-n3 iris (:constraint_component r))})
          (:results res))))

(defn provenance-ttl
  "La reificación de las proposiciones de `db` (el grafo kimun.provenance) como Turtle."
  [db g-db]
  (let [export-db (update db :contexts #(merge (:contexts g-db) %))
        g "urn:kimun:context:kimun.provenance"
        qs (filterv #(= g (nth % 3)) (:quads (turtle/quads export-db {:provenance? true :relation-meta? false :shapes? false})))]
    (:text (turtle/compile-quads export-db qs :turtle))))

(defn triples [ttl] (count (filter #(re-find #"[.;,]\s*$" %) (str/split-lines ttl))))

(let [s (:session (ps/open-project-session proyecto {:memory true}))]
  (try
    (let [db (:db (session/snapshot s))
          g-db (grammar/grammar-db)
          opts {:read-now (files/project-reader proyecto) :paths (files/repo-file-list proyecto) :grammar-db g-db}
          iris (iri/context-iris (update db :contexts #(merge (:contexts g-db) %)))
          reqs (requires-map proyecto)
          all-ctx (set (map (comp str :context) (:propositions db)))
          vocabs (into #{} (keep (fn [[c m]] (when (str/starts-with? (str (get-in m [:at :file])) "resources/kimun/vocab/") (str c)))) (merge (:contexts g-db) (:contexts db)))
          s-ctxs (shape-contexts db)
          visible (fn [variant c]
                    (case variant
                      :hoy nil
                      :a #{c}
                      :a+vocab (conj (set/intersection vocabs all-ctx) c)
                      :b-directo (conj (set (get reqs c)) c)
                      :b (closure reqs c)
                      :b+jer (conj (closure reqs c) "kimun.hierarchy")))
          variants [:hoy :a :a+vocab :b-directo :b :b+jer]
          data-cache (atom {})
          data-of (fn [ctxs] (or (get @data-cache ctxs)
                                 (let [t (core/data-graph host/host (restrict db ctxs) opts)]
                                   (swap! data-cache assoc ctxs t) t)))
          global (run-validation iris (data-of nil) (core/shapes-graph db opts))
          runs (into {}
                     (for [c s-ctxs
                           :let [shapes-ttl (core/shapes-graph (restrict db #{c}) opts)]
                           v variants
                           :let [ctxs (visible v c)
                                 data-ttl (data-of ctxs)]]
                       [[v c] {:contexts (when ctxs (count (set/intersection ctxs all-ctx)))
                               :triples (triples data-ttl)
                               :focos (focos (restrict db #{c}) (restrict db ctxs))
                               :results (set (run-validation iris data-ttl shapes-ttl))}]))
          n (fn [v c] (count (:results (runs [v c]))))
          gone (fn [v c] (set/difference (:results (runs [:hoy c])) (:results (runs [v c]))))
          born (fn [v c] (set/difference (:results (runs [v c])) (:results (runs [:hoy c]))))
          muestra (parse-long (or (opt "--muestra") "0"))]
      (say "proyecto:" proyecto)
      (say "proposiciones:" (count (:propositions db)) "| contextos con hechos:" (count all-ctx)
           "| vocabularios:" (count (set/intersection vocabs all-ctx)) "| contextos con formas:" (vec s-ctxs))
      (say "hoy, una sola corrida (lo que corre validate-shapes):" (count global) "resultados;"
           "suma de las corridas por contexto de la forma con todos los datos:" (reduce + (map #(n :hoy %) s-ctxs))
           "| mismos resultados:" (= (set global) (apply set/union #{} (map #(:results (runs [:hoy %])) s-ctxs))))
      (say)
      (say "requires de cada contexto con formas:")
      (doseq [c s-ctxs]
        (say " " c "directos:" (vec (sort (get reqs c))) "| cierre:" (count (disj (closure reqs c) c)) "contextos"))
      (say)
      (say "| contexto de la forma | variante | contextos visibles | líneas de datos | focos | resultados | desaparecen | aparecen |")
      (say "|---|---|---|---|---|---|---|---|")
      (doseq [c s-ctxs, v variants]
        (say "|" c "|" (name v) "|" (or (:contexts (runs [v c])) (count all-ctx)) "|" (:triples (runs [v c])) "|" (:focos (runs [v c]))
             "|" (n v c) "|" (count (gone v c)) "|" (count (born v c)) "|"))
      (say)
      (say "| variante | resultados (suma) | desaparecen | aparecen |")
      (say "|---|---|---|---|")
      (doseq [v variants]
        (say "|" (name v) "|" (reduce + (map #(n v %) s-ctxs)) "|" (reduce + (map #(count (gone v %)) s-ctxs))
             "|" (reduce + (map #(count (born v %)) s-ctxs)) "|"))
      (when (pos? muestra)
        (say)
        (doseq [c s-ctxs, v (rest variants)
                [label xs] [["desaparece" (gone v c)] ["aparece" (born v c)]]
                r (take muestra (sort-by pr-str xs))]
          (say (name v) c label (pr-str (select-keys r [:source-shape :focus :path :constraint])))))

      ;; de qué contexto salen los hechos que las formas de C necesitan
      (say)
      (say "hechos que las formas de cada contexto necesitan, por el contexto donde viven")
      (say "| contexto de la forma | clases objetivo | pertenencias a esas clases (contexto: cuántas) | subClassOf hacia esas clases (contexto: cuántas) |")
      (say "|---|---|---|---|")
      (let [class-rel #{"isa" "rdf/type" "vocab.rdf/type"}
            sub-rel #{"vocab.rdfs/subClassOf" "rdfs/subClassOf"}
            fmt (fn [m] (if (seq m) (str/join ", " (map (fn [[k v]] (str k ": " v)) (sort m))) "ninguna"))]
        (doseq [c s-ctxs
                :let [sdb (restrict db #{c})
                      targets (into (set (keys (:types sdb)))
                                    (comp (filter #(= "vocab.sh/targetClass" (:r %))) (keep #(get-in % [:b :term])))
                                    (:propositions sdb))
                      members (frequencies (concat (for [p (:propositions db)
                                                         :when (and (class-rel (:r p)) (contains? targets (get-in p [:b :term])))]
                                                     (str (:context p)))
                                                   (for [b (vals (:type-bindings db)) :when (contains? targets (:type b))]
                                                     (str (:context b)))))
                      subs (frequencies (for [p (:propositions db)
                                              :when (and (sub-rel (:r p)) (contains? targets (get-in p [:b :term])))]
                                          (str (:context p))))]]
          (say "|" c "|" (count targets) "|" (fmt members) "|" (fmt subs) "|")))
      (say)
      (say "subClassOf por contexto:" (pr-str (into (sorted-map) (frequencies (map (comp str :context) (filter #(#{"vocab.rdfs/subClassOf" "rdfs/subClassOf"} (:r %)) (:propositions db)))))))

      ;; b2: una corrida por contexto evaluado D
      (let [t0 (System/nanoTime)
            b2 (vec (for [d (sort all-ctx)
                     :let [vis (closure reqs d)
                           sub (restrict db vis)
                           shapes-ttl (core/shapes-graph sub opts)]
                     :when (str/includes? shapes-ttl "NodeShape")]
                 {:d d :contexts (count (set/intersection vis all-ctx))
                  :shape-ctxs (vec (filter vis s-ctxs))
                  :results (set (run-validation iris (data-of vis) shapes-ttl))}))
            b2-ms (quot (- (System/nanoTime) t0) 1000000)
            todos (apply set/union #{} (map :results b2))]
        (say)
        (say "b2: una corrida por contexto evaluado D (formas y hechos de D y de lo que D requiere)")
        (say "| D | contextos visibles | contextos con formas visibles | resultados |")
        (say "|---|---|---|---|")
        (doseq [r b2] (say "|" (:d r) "|" (:contexts r) "|" (str/join " " (:shape-ctxs r)) "|" (count (:results r)) "|"))
        (say "b2, resultados distintos:" (count todos) "| desaparecen respecto de hoy:" (count (set/difference (set global) todos))
             "| aparecen:" (count (set/difference todos (set global)))
             "| contextos con hechos que no evalúan ninguna forma:" (- (count all-ctx) (count b2))
             "|" (count b2) "validaciones en" b2-ms "ms (los datos de cada cierre ya compilados)"))

      ;; valor operacional por (hecho, contexto)
      (when-let [rel (opt "--ov")]
        (say)
        (say "valor operacional de los hechos de" rel "bajo cada contexto con formas")
        (say "| hecho (contexto, B) | bajo el contexto | variante | visible | valor | formas |")
        (say "|---|---|---|---|---|---|")
        (doseq [p (filter #(= rel (:r %)) (:propositions db))
                c s-ctxs
                v variants
                :let [ctxs (visible v c)
                      vis? (or (nil? ctxs) (contains? ctxs (str (:context p))))
                      ov (shacl-sdk/operational-value-in (restrict db ctxs) p {:results (vec (:results (runs [v c])))} :context c)]]
          (say "|" (str (:context p) ", " (get-in p [:b :term])) "|" c "|" (name v) "|" (if vis? "sí" "no")
               "|" (if vis? (:value ov) "(el hecho no está entre los datos)") "|" (pr-str (:shapes ov)) "|")))

      ;; opción c: el contexto de cada hecho, visible para la forma
      (let [prov (provenance-ttl db g-db)
            c-data (str (data-of nil) "\n" prov)
            ms (fn [f] (let [t (System/nanoTime)] (f) (quot (- (System/nanoTime) t) 1000000)))
            shapes-all (core/shapes-graph db opts)
            t-hoy (ms #(run-validation iris (data-of nil) shapes-all))
            t-c (ms #(run-validation iris c-data shapes-all))
            c-all (run-validation iris c-data shapes-all)]
        (say)
        (say "c-datos: los datos de hoy (" (triples (data-of nil)) "líneas) más la reificación (" (triples prov) "líneas);"
             "todas las formas:" (count c-all) "resultados | iguales a hoy:" (= (set c-all) (set global))
             "| una validación: hoy" t-hoy "ms, con la reificación" t-c "ms")
        (when-let [d (opt "--volcar")]
          (fs/create-dirs d)
          (spit (str (fs/path d "datos-hoy.ttl")) (data-of nil))
          (spit (str (fs/path d "reificacion.ttl")) prov)
          (spit (str (fs/path d "formas-hoy.ttl")) (core/shapes-graph db opts)))
        (when-let [f (opt "--c-formas")]
          (let [rs (run-validation iris c-data (slurp f))]
            (say "c-formas" (str (fs/file-name f) ":") (count rs) "resultados" (pr-str (mapv #(select-keys % [:source-shape :focus :constraint]) rs)))))))
    (finally (session/close! s))))
