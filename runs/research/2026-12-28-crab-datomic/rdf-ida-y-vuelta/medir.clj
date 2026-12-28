;; Corre los casos de RDF, OWL RL, SKOS y SHACL de la batería (kimun.language-battery, sin cambiarla) con
;; cada variante del traductor (comun.clj) y dice, por variante: el resultado de cada nivel, qué
;; da cada comprobación, y cuántas proposiciones y términos conservan el id y el nombre de hoy.
;;
;;   bb --config <repo>/bb.edn medir.clj [--volcar DIR] [VARIANTE…]      p. ej.  hoy 1a 1a+2a+3a
(load-file (str (babashka.fs/parent *file*) "/comun.clj"))
(require '[babashka.fs :as fs] '[clojure.set :as set] '[clojure.string :as str]
         '[comun :as c :refer [say]]
         '[kimun.language-battery.core :as battery]
         '[kimun.language-battery.outcome :as outcome])

(def args (vec *command-line-args*))
(def volcar (second (drop-while #(not= "--volcar" %) args)))
(def pedidas (remove #(or (= "--volcar" %) (= volcar %)) args))
(def todas ["hoy" "1a" "1b" "2a" "2b" "2c" "3a" "3b" "1a+2a" "1a+3a" "2a+3a" "1a+2a+3a" "1a+2b+3a" "1a+2c+3a" "1a+2a+3b" "1b+2a+3a"])
(defn conjunto [v] (if (= "hoy" v) #{} (set (map keyword (str/split v #"\+")))))

(defn terminos [db ctxs]
  (let [in? (set ctxs)]
    (into (sorted-set)
          (comp (filter #(in? (:context %))) (mapcat (juxt :a :b)) (mapcat #(if (vector? %) % [%]))
                (filter #(and (map? %) (contains? % :term))) (map #(str (when (:iri %) "#iri ") (:term %))))
          (:propositions db))))

(defn correr [v]
  (reset! c/variante (conjunto v))
  (reset! c/lecturas [])
  (reset! c/grafos {})
  (let [r (battery/run {:languages ["RDF" "OWL RL" "SKOS" "SHACL"]})]
    {:variante v :rows (filter :checks (:rows r)) :lecturas @c/lecturas :oracles (:oracles r)}))

(defn recorte [s n] (let [s (str/replace (str s) #"\s+" " ")] (if (< n (count s)) (str (subs s 0 (dec n)) "…") s)))

(def resultados (mapv correr (if (seq pedidas) pedidas todas)))
(def base (or (first (filter #(= "hoy" (:variante %)) resultados)) (correr "hoy")))

(say "implementaciones de referencia:" (pr-str (:oracles base)))
(say)
(say "## resultado por nivel")
(say)
(say "| variante | RDF 1 | RDF 2 | OWL RL 1 | OWL RL 2 | SKOS 1 | SKOS 2 | SHACL 1 | SHACL 2 |")
(say "|---|---|---|---|---|---|---|---|---|")
(doseq [{:keys [variante rows]} resultados]
  (let [cel (fn [l n] (let [row (first (filter #(and (= l (:language %)) (= n (:level %))) rows))
                            bad (remove #(true? (:ok %)) (:checks row))]
                        (str (:result row) (when (seq bad) (str " (" (str/join ", " (map :id bad)) ")")))))]
    (say (str "| `" variante "` | " (cel "RDF" 1) " | " (cel "RDF" 2) " | " (cel "OWL RL" 1) " | " (cel "OWL RL" 2) " | "
              (cel "SKOS" 1) " | " (cel "SKOS" 2) " | " (cel "SHACL" 1) " | " (cel "SHACL" 2) " |"))))
(say)
(say "## cada comprobación")
(doseq [{:keys [variante rows]} resultados]
  (say)
  (say (str "### `" variante "`"))
  (doseq [row rows]
    (say (str (:language row) " · nivel " (:level row) " · " (:result row)))
    (doseq [ck (:checks row)]
      (say (str "  " (case (:ok ck) true "ok    " false "FALLA " "NO SE HIZO ") " [" (:id ck) "] "
                (recorte (or (:found ck) (:could-not-run ck)) 420))))))
(say)
(say "## ids y nombres frente a hoy (la lectura «predicates declared» de cada caso)")
(say)
(say "| variante | caso | proposiciones | con el mismo id que hoy | ids nuevos | ids que desaparecen | términos | términos con el mismo nombre que hoy | contextos que el traductor crea además de los grafos |")
(say "|---|---|---|---|---|---|---|---|---|")
(defn lectura
  "La lectura `i` (0 como está escrito, 1 con los predicados declarados, 2 el control) del
   `caso` en `res`: las de RDF son las que leen `vocab.g1`; las de OWL RL, `vocab.libros`."
  [res caso i]
  (let [de? (fn [l] (some #{(if (= "RDF" caso) "vocab.g1" "vocab.libros")} (:contexts l)))]
    (nth (filter de? (:lecturas res)) i nil)))
(doseq [{:keys [variante] :as res} resultados
        caso ["RDF" "OWL RL"]]
  (let [l (lectura res caso 1) b (lectura base caso 1)
        ids (fn [x] (set (map :id (filter #((set (:contexts x)) (:context %)) (:propositions (:db x))))))
        li (ids l) bi (ids b)
        lt (terminos (:db l) (:contexts l)) bt (terminos (:db b) (:contexts b))]
    (say (str "| `" variante "` | " caso " | " (count li) " | " (count (set/intersection li bi)) " | " (count (set/difference li bi)) " | "
              (count (set/difference bi li)) " | " (count lt) " | " (count (set/intersection lt bt)) " | "
              (let [e (map :file (:extra l))] (if (seq e) (str/join ", " (map #(str "`vocab." (first (fs/split-ext (fs/file-name %))) "`") e)) "ninguno")) " |"))))
(when volcar
  (fs/create-dirs volcar)
  (doseq [{:keys [variante] :as res} resultados
          [caso nombre i] [["RDF" "rdf-escrito" 0] ["RDF" "rdf-declarado" 1] ["OWL RL" "owlrl-escrito" 0]]
          :let [l (lectura res caso i)]]
    (spit (str volcar "/" variante "-" nombre ".clj")
          (str/join "\n;; ----------------------------------------\n"
                    (concat (:texts l) (map #(str ";; contexto que el traductor crea: " (:file %) "\n" (:text %)) (:extra l)))))))
(System/exit 0)
