;; Coherencia por contexto: qué hay hoy en el db de la sesión de un proyecto y qué saldría si la
;; coherencia se juzgara dentro de cada discurso. No toca el producto: abre el proyecto en memoria,
;; toma el db de la sesión y llama a las mismas funciones que `validate-shapes`
;; (kimun.shacl.core/data-graph, shapes-graph, semantic/validate) con el db recortado.
;;
;;   bb --config <repo>/bb.edn modelo.clj PROYECTO [--bajo "hijo<padre,hijo2<padre"] [--requires] [--muestra N]
;; (con candado y tope de memoria: docs/operacion-agentes.md; ver modelo.sh).
;;
;; Secciones de la salida:
;;   A  un hecho, un contexto: qué es `:context` en cada proposición
;;   B  la misma forma (R A B) dicha en varios contextos, y el costo en ids de cada representación
;;   C  el contexto como término: si algo se predica de un contexto
;;   D  de dónde podría salir hoy una taxonomía de contextos
;;   E  coherencia por discurso, con una taxonomía dada por parámetro (ninguna vive hoy en el grafo):
;;        sin   cada discurso solo: valen los hechos y las reglas dichos en él
;;        bajo  la de `--bajo` (escrita a mano para la medida): en D vale lo dicho en D y en los
;;              discursos que lo contienen
;;        req   la que se lee de los `(:require …)` de cada `ns` (con `--requires`)
;;      y el choque escrito con la forma de docs/v2/14-juego-del-lenguaje.md §6.
(require '[babashka.fs :as fs]
         '[clojure.edn :as edn]
         '[clojure.set :as set]
         '[clojure.string :as str]
         '[kimun.graph.hierarchy :as hierarchy]
         '[kimun.host.interface :as host]
         '[kimun.kernel.interface.canon :as canon]
         '[kimun.project-files.interface.project-files :as files]
         '[kimun.project-session.interface :as ps]
         '[kimun.rdf.interface.iri :as iri]
         '[kimun.semantic-engine.interface.semantic-engine :as semantic]
         '[kimun.session.interface.session :as session]
         '[kimun.shacl.core :as core]
         '[kimun.vocabulary.interface.vocabulary :as grammar])

(def args *command-line-args*)
(def proyecto (str (fs/canonicalize (first args))))
(defn opt [k] (second (drop-while #(not= k %) args)))
(defn flag? [k] (boolean (some #{k} args)))
(def repo (str (fs/canonicalize (fs/path (fs/parent *file*) "../../../.."))))
(def muestra (parse-long (or (opt "--muestra") "5")))
(defn say [& xs] (apply println xs) (flush))

;; ------------------------------------------------------------ taxonomías

(defn ns-requires [text]
  (let [form (try (edn/read-string {:default (fn [_ v] v)} text) (catch Exception _ nil))]
    (when (and (seq? form) (= 'ns (first form)))
      [(str (second form))
       (into #{} (comp (filter #(and (seq? %) (= :require (first %))))
                       (mapcat rest)
                       (map #(str (if (vector? %) (first %) %))))
             (drop 2 form))])))

(defn requires-map [root]
  (let [texts (concat (map :text (ps/project-sources root))
                      (map (comp slurp str) (fs/glob (fs/path repo "resources/kimun/vocab") "*.clj")))]
    (reduce (fn [m [c rs]] (update m c (fnil into #{}) rs)) {} (keep ns-requires texts))))

(defn parse-bajo [s]
  (reduce (fn [m pair] (let [[h p] (str/split (str/trim pair) #"<")] (update m h (fnil conj #{}) p)))
          {} (when s (remove str/blank? (str/split s #",")))))

(defn closure
  "`c` y todos los discursos que lo contienen según `padres` (hijo -> #{padres})."
  [padres c]
  (loop [seen #{} todo [c]]
    (if-let [x (peek todo)]
      (if (seen x) (recur seen (pop todo)) (recur (conj seen x) (into (pop todo) (get padres x))))
      seen)))

;; ------------------------------------------------------------ recortar y validar

(defn restrict [db ctxs]
  (if (nil? ctxs)
    db
    (let [in? #(contains? ctxs (str (:context %)))]
      (-> db
          (update :propositions #(filterv in? %))
          (update :types #(into {} (filter (comp in? val)) %))
          (update :type-bindings #(into {} (filter (comp in? val)) %))))))

(def class-rel #{"isa" "rdf/type" "vocab.rdf/type"})

(defn shape-contexts [db]
  (sort (into (set (map (comp str :context val) (:types db)))
              (comp (filter #(and (class-rel (:r %)) (= {:term "vocab.sh/NodeShape"} (:b %)))) (map (comp str :context)))
              (:propositions db))))

(def decode-n3 @#'core/decode-n3)

(defn run-validation [iris data-ttl shapes-ttl]
  (let [res (semantic/validate (semantic/engine) {:text data-ttl :format :turtle} {:text shapes-ttl :format :turtle})]
    (mapv (fn [r] {:focus (decode-n3 iris (:focus r)) :path (decode-n3 iris (:path r))
                   :severity (decode-n3 iris (:severity r))
                   :source-shape (decode-n3 iris (:source_shape r))
                   :constraint (decode-n3 iris (:constraint_component r))})
          (:results res))))

(defn conflicto
  "El resultado `r` de una validación sobre `data-db`, escrito con la forma del conflicto lógico
   de 14 §6: `{:context :facts :kind :candidates}`, más la regla que hace incompatibles los hechos.
   `:facts` son las proposiciones de `data-db` sobre el foco y la relación del resultado."
  [d data-db r]
  (let [fs (filterv #(and (= (str (:focus r)) (str (get-in % [:a :term]))) (= (str (:path r)) (str (:r %))))
                    (:propositions data-db))
        hecho (fn [p] {:id (subs (:id p) 0 8) :b (get-in p [:b :term]) :dicho-en (:context p)
                       :fuentes (vec (sort (map :path (or (not-empty (:sources p)) (some-> (:source p) vector)))))})]
    {:context d
     :kind :contradiction
     :rule (str (:source-shape r))
     :constraint (str (:constraint r))
     :facts (mapv hecho fs)
     :candidates (mapv (fn [p] (get-in p [:b :term])) fs)}))

;; ------------------------------------------------------------ corrida

(let [s (:session (ps/open-project-session proyecto {:memory true}))]
  (try
    (let [db (:db (session/snapshot s))
          props (:propositions db)
          g-db (grammar/grammar-db)
          opts {:read-now (files/project-reader proyecto) :paths (files/repo-file-list proyecto) :grammar-db g-db}
          iris (iri/context-iris (update db :contexts #(merge (:contexts g-db) %)))
          all-ctx (into (sorted-set) (map (comp str :context)) props)
          vocabs (into #{} (keep (fn [[c m]] (when (str/starts-with? (str (get-in m [:at :file])) "resources/kimun/vocab/") (str c))))
                       (merge (:contexts g-db) (:contexts db)))
          propios (into (sorted-set) (remove #(or (vocabs %) (str/starts-with? % "kimun."))) all-ctx)
          reqs (requires-map proyecto)]
      (say "proyecto:" proyecto)
      (say "proposiciones:" (count props) "| contextos con hechos:" (count all-ctx)
           "| de ellos, vocabularios que kimun trae:" (count (set/intersection vocabs all-ctx))
           "| calculados por kimun (kimun.*):" (count (filter #(str/starts-with? % "kimun.") all-ctx))
           "| del proyecto:" (count propios) (pr-str (vec propios)))

      ;; ---------------------------------------------------------------- A
      (say)
      (say "## A. Un hecho, un contexto")
      (say "tipo del valor de :context en cada proposición:" (pr-str (frequencies (map #(if (nil? (:context %)) "nil" (.getSimpleName (class (:context %)))) props))))
      (say "proposiciones cuyo :context es una colección:" (count (filter (comp coll? :context) props))
           "| sin contexto (nil):" (count (filter (comp nil? :context) props)))
      (say "el id sale de {:r :a :b :context}: de" (min 200 (count props)) "proposiciones recalculadas con canon/digest, coinciden"
           (count (filter #(= (:id %) (canon/digest host/host (select-keys % [:r :a :b :context]))) (take 200 props))))

      ;; ---------------------------------------------------------------- B
      (say)
      (say "## B. La misma forma (R A B) en varios contextos, y el costo en ids")
      (let [by-rab (group-by (juxt :r :a :b) props)
            shared (filter #(< 1 (count (set (map :context (val %))))) by-rab)
            p0 (first props)
            como-conjunto (canon/digest host/host (assoc (select-keys p0 [:r :a :b]) :context [(:context p0)]))]
        (say "proposiciones (ids de hoy):" (count props) "| formas (R A B) distintas:" (count by-rab)
             "| formas dichas en más de un contexto:" (count shared)
             "| proposiciones que son una de esas formas:" (reduce + (map (comp count val) shared)))
        (doseq [[[r a b] ps] (take muestra (sort-by (comp pr-str key) shared))]
          (say "  " (pr-str (list (symbol r) (or (:term a) a) (or (:term b) b)))
               "en" (pr-str (mapv (juxt :context #(subs (:id %) 0 8)) (sort-by :context ps)))))
        (say "un contexto escrito como colección de uno da otro id que el de hoy:"
             (not= (:id p0) como-conjunto) (str "(" (subs (:id p0) 0 8) " / " (subs como-conjunto 0 8) ")"))
        (say "| representación de un hecho que responde a k contextos | ids de hoy que cambian | proposiciones de hoy que se funden |")
        (say "|---|---|---|")
        (say "| k proposiciones, una por contexto (como hoy), unidas por un hecho que lo diga | 0 | 0 |")
        (say "| una proposición con un conjunto de contextos en su identidad; el conjunto de uno se escribe como hoy | 0 | 0 |")
        (say "| ídem, sin esa excepción (todo contexto es un conjunto) |" (count props) "| 0 |")
        (say "| la forma (R A B) con id propio y el contexto dicho de ella, al lado del id de hoy | 0 | 0 (se agregan" (count by-rab) "ids de forma) |")
        (say "| la forma (R A B) con id propio y el id de la afirmación derivado del par (forma, contexto) |" (count props)
             "| 0 (" (count shared) "formas pasan a tener más de una afirmación) |"))

      ;; ---------------------------------------------------------------- C
      (say)
      (say "## C. El contexto como término")
      (let [term-of (fn [n] (when (and (map? n) (contains? n :term)) (str (:term n))))
            sobre (fn [c] (filter #(or (= c (term-of (:a %))) (= c (term-of (:b %)))) props))
            con-meta (set (keys (:contexts db)))]
        (say "contextos con hechos:" (count all-ctx) "| con entrada en (:contexts db):" (count (set/intersection con-meta all-ctx))
             "| claves de una entrada:" (pr-str (some-> (first (vals (:contexts db))) keys sort vec)))
        (say "contextos del proyecto sin entrada en (:contexts db):" (pr-str (vec (remove con-meta propios))))
        (say "| contexto del proyecto | proposiciones dichas en él | proposiciones cuyo A o B es un término con ese nombre |")
        (say "|---|---|---|")
        (doseq [c propios]
          (say "|" c "|" (count (filter #(= c (str (:context %))) props)) "|" (count (sobre c)) "|"))
        (say "en todos los contextos con hechos: proposiciones cuyo A o B es un término con el nombre de un contexto:"
             (reduce + (map (comp count sobre) all-ctx))))

      ;; ---------------------------------------------------------------- D
      (say)
      (say "## D. De dónde podría salir hoy una taxonomía de contextos")
      (say "`(:require …)` de cada `ns` del proyecto (dato del archivo; no está en el db):")
      (doseq [c propios] (say "  " c "->" (pr-str (vec (sort (get reqs c))))))
      (say "nombre con puntos cuyo prefijo es otro contexto con hechos:"
           (pr-str (vec (for [c all-ctx :let [p (hierarchy/dotted-parent c)] :when (and p (all-ctx p))] [c p]))))
      (say "nombre con puntos cuyo prefijo no es ningún contexto:"
           (count (for [c all-ctx :let [p (hierarchy/dotted-parent c)] :when (and p (not (all-ctx p)))] c)) "de" (count all-ctx))
      (let [sub #{"vocab.rdfs/subClassOf" "rdfs/subClassOf" "vocab.skos/broader" "skos/broader"}
            t (fn [n] (when (map? n) (some-> (:term n) str)))]
        (say "proposiciones subClassOf o skos:broader entre dos nombres de contexto:"
             (count (filter #(and (sub (:r %)) (all-ctx (t (:a %))) (all-ctx (t (:b %)))) props))))

      ;; ---------------------------------------------------------------- E
      (say)
      (say "## E. Coherencia por discurso")
      (let [bajo (parse-bajo (opt "--bajo"))
            taxos (cond-> [["sin" {}]]
                    (seq bajo) (conj ["bajo" bajo])
                    (flag? "--requires") (conj ["req" reqs]))
            s-ctxs (shape-contexts db)
            data-cache (atom {})
            data-of (fn [ctxs] (or (get @data-cache ctxs)
                                   (let [t (core/data-graph host/host (restrict db ctxs) opts)]
                                     (swap! data-cache assoc ctxs t) t)))
            hoy (run-validation iris (data-of nil) (core/shapes-graph db opts))]
        (say "contextos donde se dice alguna regla (forma SHACL):" (pr-str (vec s-ctxs)))
        (when (seq bajo) (say "taxonomía `bajo` (escrita a mano para esta medida; no está en el grafo):" (pr-str bajo)))
        (say)
        (say "hoy (una corrida, todos los contextos juntos):" (count hoy) "resultados")
        (doseq [r (take muestra hoy)]
          (say "  " (pr-str (dissoc (conflicto :todos-juntos db r) :kind))))
        (doseq [[nombre padres] taxos]
          (let [t0 (System/nanoTime)
                runs (vec (for [d all-ctx
                                :let [vale (closure padres d)
                                      sub (restrict db vale)
                                      shapes-ttl (core/shapes-graph sub opts)]
                                :when (str/includes? shapes-ttl "NodeShape")]
                            {:d d :vale (set/intersection vale all-ctx)
                             :reglas (vec (filter vale s-ctxs))
                             :sub sub
                             :results (run-validation iris (data-of vale) shapes-ttl)}))
                ms (quot (- (System/nanoTime) t0) 1000000)
                todos (set (mapcat :results runs))]
            (say)
            (say (str "taxonomía `" nombre "`: una corrida por discurso D con alguna regla que valga en él"))
            (say "| discurso D | discursos cuyos dichos valen en D | reglas dichas en | choques |")
            (say "|---|---|---|---|")
            (doseq [r runs]
              (say "|" (:d r) "|" (count (:vale r)) (if (< (count (:vale r)) 6) (pr-str (vec (:vale r))) "") "|" (str/join " " (:reglas r)) "|" (count (:results r)) "|"))
            (say "discursos con hechos donde no vale ninguna regla:" (- (count all-ctx) (count runs))
                 "| choques distintos:" (count todos)
                 "| de hoy que desaparecen:" (count (set/difference (set hoy) todos))
                 "| que aparecen:" (count (set/difference todos (set hoy)))
                 "|" (count runs) "validaciones en" ms "ms")
            (doseq [r runs, x (take muestra (:results r))]
              (say "  " (pr-str (conflicto (:d r) (:sub r) x)))))))
      (say)
      (say "fin"))
    (finally (session/close! s))))
