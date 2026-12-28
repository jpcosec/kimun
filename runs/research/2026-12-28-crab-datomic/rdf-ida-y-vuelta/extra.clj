;; Medidas sobre el caso de RDF de la batería que sus comprobaciones no hacen, por variante:
;;   A  cuántos nodos distintos del grafo de kimun tiene cada cosa que los dos grafos nombran
;;   B  qué contesta «todo lo que se dice de ana» en el grafo de kimun (sin pasar por RDF)
;;   C  qué escribe el export completo (el de `kimun export-rdf`, con las relaciones declaradas)
;;      que el conjunto de datos no dice, y en qué grafo
;;   D  a qué vuelve un IRI al leerlo con la inversa del export (kimun.rdf.iri/iri->ref)
;;   E  si una sesión acepta una afirmación cuya cabeza no es una relación declarada
;;
;;   bb --config <repo>/bb.edn extra.clj
(load-file (str (babashka.fs/parent *file*) "/comun.clj"))
(require '[clojure.edn :as edn] '[clojure.set :as set] '[clojure.string :as str]
         '[comun :as c :refer [say]]
         '[kimun.language-battery.rdf]
         '[kimun.language-battery.translate :as translate]
         '[kimun.rdf.interface.iri :as iri]
         '[kimun.rdf.interface.turtle :as turtle]
         '[kimun.semantic-engine.interface.semantic-engine :as semantic])

(def en (semantic/engine))
(def case-edn (edn/read-string (translate/resource-text "rdf/case.edn")))
(def text (translate/resource-text "rdf/dataset.trig"))
(def quads (translate/dataset-quads en text))
;; el mismo conjunto de datos con cada predicado declarado propiedad, como lo arma la batería:
;; es lo único que el traductor de hoy escribe entero, y sirve de base para comparar
(def declared-text (@#'kimun.language-battery.rdf/declared-text text quads))
(def declared-quads (translate/dataset-quads en declared-text))
(def ana "http://example.org/ana")
(defn conjunto [v] (if (= "hoy" v) #{} (set (map keyword (str/split v #"\+")))))

(defn leer [v & [qs]]
  (reset! c/variante (conjunto v))
  (reset! c/grafos {})
  (let [contexts (c/->propositions (or qs quads) case-edn)
        db (c/read-db contexts)]
    {:contexts contexts :db db :names (mapv :context contexts)}))

(defn nodos [db]
  (for [p (:propositions db) n (mapcat #(if (vector? %) % [%]) [(:a p) (:b p)]) :when (and (map? n) (contains? n :term))]
    [n (:context p)]))

(say "## A y B: los nodos de cada cosa nombrada en los dos grafos, y qué se dice de ana")
(say)
(say "Sobre el conjunto de datos con los predicados declarados (lo que el traductor de hoy escribe entero).")
(say "«relaciones de `ex:knows`» son las relaciones declaradas cuyo IRI es ese; «nodos de `ex:knows`», los términos que lo nombran como A o B.")
(say)
(say "| variante | nodos de `ex:ana` | nodos de `ex:beto` | proposiciones con ese nodo de ana como A, por nodo y contexto | relaciones de `ex:knows` | nodos de `ex:knows` |")
(say "|---|---|---|---|---|---|")
(doseq [v ["hoy" "2a" "2b" "2c"]]
  (let [{:keys [db names]} (leer v declared-quads)
        iris (iri/context-iris db)
        in? (set names)
        de (fn [i] (sort-by pr-str (distinct (for [[n ctx] (nodos db) :when (and (in? ctx) (= i (iri/node-iri iris n)))] n))))
        show (fn [n] (str (when (:iri n) "#iri ") (:term n)))
        dichos (for [n (de ana)]
                 (str "`" (show n) "`: "
                      (str/join ", " (for [[ctx k] (sort (frequencies (map :context (filter #(and (= n (:a %)) (in? (:context %))) (:propositions db)))))]
                                       (str k " en " ctx)))))
        puentes (filter #(= "vocab.puentes" (:context %)) (:propositions db))]
    (say (str "| `" v "` | " (count (de ana)) ": " (str/join ", " (map #(str "`" (show %) "`") (de ana)))
              " | " (count (de "http://example.org/beto"))
              " | " (str/join "; " dichos)
              (when (seq puentes) (str "; más " (count puentes) " puentes `owl:sameAs` en `vocab.puentes`"))
              " | " (str/join ", " (for [[r _] (sort-by key (:relations db)) :when (= "http://example.org/knows" (iri/node-iri iris {:term r}))] (str "`" r "`")))
              " | " (str/join ", " (map #(str "`" (show %) "`") (de "http://example.org/knows")))
              " |"))))

(say)
(say "## C: el export completo frente al conjunto de datos (como está escrito)")
(say)
(say "`solo relaciones` es lo que la batería compara más las relaciones declaradas (`:relation-meta? true`, sin procedencia).")
(say)
(say "| variante | cuádruplas del conjunto de datos | export de la batería | export con relaciones | de más, por grafo |")
(say "|---|---|---|---|---|")
(doseq [v ["hoy" "1a" "1a+3a" "1a+2a+3a"]]
  (let [{:keys [db names contexts]} (leer v)
        todos (distinct (concat names (map #(str "vocab." (second (re-find #"vocab/([^/.]+)\.clj" (:file %)))) (mapcat :extra-sources contexts))))
        q (fn [ctxs meta?] (:quads (turtle/quads db {:contexts (set ctxs) :provenance? false :relation-meta? meta?})))
        plain (q names false)
        full (q todos true)
        extra (remove (set plain) full)]
    (say (str "| `" v "` | " (count quads) " | " (count plain) " | " (count full) " | "
              (if (seq extra)
                (str/join "; " (for [[g n] (sort-by (comp str key) (frequencies (map #(nth % 3) extra)))] (str n " en `<" g ">`")))
                "nada") " |"))
    (when (= v "1a+2a+3a")
      (say)
      (say "las de más con `1a+2a+3a`:")
      (doseq [[s p o g] extra] (say (str "  " (turtle/nt-term s) " " (turtle/nt-term p) " " (turtle/nt-term o) " <" g ">"))))))

(say)
(say "## D: a qué vuelve un IRI con la inversa del export (`kimun.rdf.iri/iri->ref`)")
(say)
(say "Sobre el conjunto de datos con los predicados declarados.")
(say)
(say "| variante | `http://example.org/ana` | `http://example.org/g1` | el nombre con que el export escribe el grafo g1 | y a qué vuelve ese nombre |")
(say "|---|---|---|---|---|")
(doseq [v ["hoy" "2a" "2a+3a" "2a+3b"]]
  (let [{:keys [db]} (leer v declared-quads)
        iris (iri/context-iris db)
        g (some (fn [[_ _ _ g]] (when (and g (re-find #"g1" g)) g))
                (:quads (turtle/quads db {:contexts #{"vocab.g1"} :provenance? false :relation-meta? false})))]
    (say (str "| `" v "` | `" (pr-str (iri/iri->ref iris ana)) "` | `" (pr-str (iri/iri->ref iris "http://example.org/g1")) "` | `" g "` | `" (pr-str (iri/iri->ref iris g)) "` |"))))

(say)
(say "## E: una afirmación cuya cabeza no es una relación declarada")
(say)
(reset! c/variante #{})
(doseq [[que body] [["cabeza sin declarar" "(knows ana beto)"]
                    ["cabeza con assert-prop y un nombre sin declarar" "(assert-prop knows ana beto)"]
                    ["cabeza que es un IRI" "(assert-prop #iri \"http://example.org/knows\" ana beto)"]
                    ["cabeza declarada (control)" "(relation knows \"conoce a\")\n(knows ana beto)"]]]
  (let [src {:file "resources/kimun/vocab/prueba.clj" :text (str "(ns vocab.prueba \"prueba\" {:iri \"http://example.org/\"})\n" body "\n")}
        r (try (let [db (c/open-db [src])] (str "se lee: " (count (filter #(= "vocab.prueba" (:context %)) (:propositions db))) " proposición(es)"))
               (catch Exception e (str "no se lee: " (:type (ex-data e)) " · " (ex-message e))))]
    (say (str "- " que ": `" (str/replace body "\n" " ") "` → " r))))
(say)
(say "## F: ¿se sigue de RDF que un predicado usado es una propiedad? (owlrl, perfil RDFS, sobre el grafo g1 como está escrito)")
(say)
(let [g1 (translate/n-triples (filter #(= "http://example.org/g1" (:g %)) quads))
      r (semantic/reason en {:text g1 :format :nt} :rdfs)
      lines (set (map str/trim (str/split-lines (str (:inferred r)))))
      want "<http://example.org/knows> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://www.w3.org/1999/02/22-rdf-syntax-ns#Property> ."]
  (say (str "- motor: " (:engine r) " · deduce " (count lines) " afirmaciones del grafo g1 (5 afirmaciones, ninguna declara una propiedad)"))
  (say (str "- ¿deduce `" want "`? " (if (lines want) "sí" "no")))
  (doseq [l (sort (filter #(str/includes? % "22-rdf-syntax-ns#Property") lines))] (say (str "    " l))))

(say)
(say "## G: qué guarda kimun de un contexto del caso, y si algo se predica de él")
(say)
(let [{:keys [db]} (leer "hoy" declared-quads)
      ctx-names (set (keys (:contexts db)))
      about (filter (fn [p] (some #(and (map? %) (ctx-names (:term %))) [(:a p) (:b p)])) (:propositions db))]
  (say (str "- `(get (:contexts db) \"vocab.g1\")` → `" (pr-str (get (:contexts db) "vocab.g1")) "`"))
  (say (str "- contextos del db: " (count ctx-names) " · proposiciones cuyo A o B es el nombre de un contexto: " (count about))))
(System/exit 0)
