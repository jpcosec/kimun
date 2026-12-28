;; Lo que comparten los scripts de esta carpeta: las variantes del traductor de RDF a
;; proposiciones, puestas en el proceso sin tocar el producto (se redefine la var y todos los
;; llamadores pasan por ella), y la lectura de los vocabularios que kimun trae.
;;
;; Variantes (una por defecto; `hoy` es el código sin parche):
;;   defecto 1, qué predicados se escriben
;;     1a  un predicado del espacio de nombres propio que nadie declaró propiedad se declara
;;         `(relation local "<iri>")` (parche de kimun.vocabulary.compiler/classify-properties)
;;     1b  1a, y además un predicado de un espacio de nombres que kimun no conoce se declara
;;         en un contexto `vocab.<auto>` creado para ese espacio de nombres
;;   defecto 2, de qué contexto es un término (parche de kimun.language-battery.translate/->propositions)
;;     2a  el término es del espacio de nombres: un contexto `vocab.<prefijo>` por espacio de
;;         nombres con las relaciones, y cada grafo es un contexto que solo tiene afirmaciones
;;     2b  el término es su IRI (`#iri "…"`), sin contexto
;;     2c  como hoy, más un contexto de puentes `(owl/sameAs vocab.g1/x vocab.g2/x)`
;;   defecto 3, el nombre del grafo (parche de kimun.rdf.turtle/graph-of)
;;     3a  el contexto declara el IRI de su grafo (`{:graph "…"}` en su `ns`) y el export lo usa
;;     3b  el export usa como nombre del grafo el `:iri` del contexto (su espacio de nombres)
(ns comun
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [kimun.graph.interface.literal :as literal]
            [kimun.language-battery.translate :as translate]
            [kimun.rdf.interface.iri :as iri]
            [kimun.rdf.turtle :as turtle]
            [kimun.session.interface.session :as session]
            [kimun.vocabulary.compiler :as compiler]
            [kimun.vocabulary.interface.vocabulary :as vocabulary]))

(def repo (str (fs/canonicalize (fs/path (fs/parent *file*) "../../../.."))))
(defn say [& xs] (apply println xs) (flush))

(def variante
  "Las variantes activas: un conjunto de :1a :1b :2a :2b :2c :3a :3b."
  (atom #{}))

(defn activa? [k] (contains? @variante k))

;; ------------------------------------------------------------ vocabularios que kimun trae

(defn ns-meta
  "El mapa de metadatos del `ns` con que empieza `clj-text`, más `:ns`."
  [clj-text]
  (let [form (edn/read-string {:default (fn [tag v] (if-let [f (literal/tag-reader tag)] (f v) v))} clj-text)]
    (when (and (seq? form) (= 'ns (first form)))
      (assoc (or (first (filter map? (drop 2 form))) {}) :ns (str (second form))))))

(def manifest (edn/read-string (slurp (str repo "/resources/kimun/vocab/sources.edn"))))

(defn compiled-text [p] (slurp (str repo "/resources/kimun/vocab/" p ".clj")))

(defn known
  "`{:vocabs {iri prefijo} :relations {iri {:prefix :local :kind}}}` de los vocabularios
   compilados, sin `exclude` (como kimun.vocabulary.core/scan-compiled-dir)."
  [exclude]
  (reduce (fn [acc f]
            (let [stem (first (fs/split-ext (fs/file-name f)))]
              (if (= stem exclude)
                acc
                (let [txt (slurp (str f))]
                  (cond-> (update acc :relations merge (compiler/read-declared-relations txt))
                    (:iri (ns-meta txt)) (assoc-in [:vocabs (:iri (ns-meta txt))] stem))))))
          {:vocabs (into {} (keep (fn [[k v]] (when (:iri v) [(:iri v) (name k)]))) manifest) :relations {}}
          (sort (fs/glob (str repo "/resources/kimun/vocab") "*.clj"))))

;; ------------------------------------------------------------ defecto 1: predicados sin declarar

(defn split-ns
  "`[espacio-de-nombres local]` del IRI `s`: se corta después del último `#` o `/`."
  [s]
  (let [i (max (.lastIndexOf ^String s "#") (.lastIndexOf ^String s "/"))]
    (when (pos? i) [(subs s 0 (inc i)) (subs s (inc i))])))

(def classify-original @#'compiler/classify-properties)

(defn classify-1a
  "`classify-properties` más: todo IRI usado como predicado, del espacio de nombres propio y
   con un nombre local que Clojure acepta, que la fuente no declaró propiedad."
  [triples own-iri]
  (let [r (classify-original triples own-iri)]
    (if-not (or (activa? :1a) (activa? :1b))
      r
      (reduce (fn [acc p]
                (if (and (str/starts-with? p own-iri)
                         (compiler/valid-local? (subs p (count own-iri)))
                         (not (contains? (:relations acc) p)))
                  (assoc-in acc [:relations p] {:local (subs p (count own-iri)) :doc p :kind :property})
                  acc))
              r
              (sort (distinct (keep #(get-in % [:p :iri]) triples)))))))

(alter-var-root #'compiler/classify-properties (constantly classify-1a))

(defn auto-prefix
  "Un nombre de contexto para el espacio de nombres `ns-iri` que kimun no conoce."
  [ns-iri taken]
  (let [parts (remove str/blank? (str/split (str/replace ns-iri #"^[a-z]+://" "") #"[/#]"))
        base (str/lower-case (str/replace (or (last parts) "x") #"[^A-Za-z0-9]" ""))
        base (if (re-matches #"[a-z][a-z0-9]*" base) base (str "ns" base))]
    (first (remove taken (cons base (map #(str base %) (iterate inc 2)))))))

(defn stubs-for
  "Para los predicados de `triples` que ni el espacio de nombres propio ni `kn` declaran y que
   están en un espacio de nombres que nadie conoce: un contexto `vocab.<auto>` por espacio de
   nombres. `{:vocabs {iri prefijo} :relations {iri info} :sources [{:file :text}]}`."
  [triples own-iri kn]
  (let [undeclared (for [p (sort (distinct (keep #(get-in % [:p :iri]) triples)))
                         :when (and (not (str/starts-with? p own-iri))
                                    (not (contains? (:relations kn) p))
                                    (not (some #(str/starts-with? p %) (keys (:vocabs kn)))))
                         :let [[n l] (split-ns p)]
                         :when (and n (compiler/valid-local? l))]
                     [n l p])
        by-ns (group-by first undeclared)]
    (reduce (fn [acc [n rows]]
              (let [pfx (auto-prefix n (set (concat (vals (:vocabs kn)) (vals (:vocabs acc)))))]
                (-> acc
                    (assoc-in [:vocabs n] pfx)
                    (update :relations into (for [[_ l p] rows] [p {:prefix pfx :local l :kind :property}]))
                    (update :sources conj
                            {:file (str "resources/kimun/vocab/" pfx ".clj")
                             :text (str "(ns vocab." pfx "\n  \"Espacio de nombres " n " (declarado por el traductor)\"\n  {:iri " (pr-str n) "})\n\n"
                                        (str/join "\n" (for [[_ l p] (sort rows)] (str "(relation " l " " (pr-str p) ")"))) "\n")}))))
            {:vocabs {} :relations {} :sources []}
            (sort-by key by-ns))))

;; ------------------------------------------------------------ defecto 3: el nombre del grafo

(def grafos
  "Contexto → IRI del grafo que el traductor leyó (lo que 3a guardaría en el `ns` del contexto)."
  (atom {}))

(def contextos-del-db
  "Los contextos del db que se está exportando (`(:contexts db)`), para 3b."
  (atom {}))

(def graph-of-original @#'turtle/graph-of)
(def quads-original turtle/quads)

(alter-var-root #'turtle/quads
                (constantly (fn [db opts]
                              (reset! contextos-del-db (or (:contexts db) {}))
                              (quads-original db opts))))

(alter-var-root #'turtle/graph-of
                (constantly (fn [ctx]
                              (cond
                                (nil? ctx) nil
                                (and (activa? :3a) (get @grafos (str ctx))) (get @grafos (str ctx))
                                (and (activa? :3b) (:iri (get @contextos-del-db (str ctx)))) (:iri (get @contextos-del-db (str ctx)))
                                :else (graph-of-original ctx)))))

;; ------------------------------------------------------------ defecto 2: de qué contexto es un término

(def bundled @#'translate/bundled)
(def context-prefix @#'translate/context-prefix)
(def propositions-original translate/->propositions)
(def read-db-original translate/read-db)

(defn relation-line [{:keys [local doc kind]}]
  (if (= :property kind)
    (str "(relation " local " " (pr-str doc) ")")
    (str "(relation " local " " (pr-str doc) " {:kind " kind "})")))

(defn namespace-context
  "El contexto del espacio de nombres `ns-iri` (2a, 2b): solo las relaciones que los
   `statements` declaran (o usan, con 1a), con la regla del compilador."
  [statements ns-iri pfx]
  (let [rels (:relations (@#'compiler/classify-properties (mapv #(select-keys % [:s :p :o]) statements) ns-iri))]
    {:relations (into {} (for [[i r] rels] [i {:prefix pfx :local (:local r) :kind (:kind r)}]))
     :source {:file (str "resources/kimun/vocab/" pfx ".clj")
              :text (str "(ns vocab." pfx "\n  \"Espacio de nombres " ns-iri "\"\n  {:iri " (pr-str ns-iri) "})\n\n"
                         (str/join "\n" (map relation-line (sort-by :local (vals rels)))) "\n")}}))

(defn ->propositions
  "`kimun.language-battery.translate/->propositions` con las variantes activas. Cada contexto
   que devuelve lleva además `:extra-sources`: los contextos que el traductor creó y que no son
   un grafo del caso (espacios de nombres, puentes)."
  [statements {:keys [namespace vocabularies prefix] :as how}]
  (let [{:keys [vocabs relations]} (bundled vocabularies)
        kn {:vocabs vocabs :relations relations}
        named? (some :g statements)
        por-espacio? (and named? (or (activa? :2a) (activa? :2b)))
        ns-pfx (auto-prefix namespace (set (vals vocabs)))
        nsc (when por-espacio? (namespace-context statements namespace ns-pfx))]
    (vec (for [[g ts] (sort-by (comp str key) (group-by :g statements))
               :let [triples (mapv #(select-keys % [:s :p :o]) ts)
                     own (if por-espacio? g namespace)
                     kn (cond-> kn
                          nsc (update :relations merge (:relations nsc))
                          (and nsc (activa? :2a)) (assoc-in [:vocabs namespace] ns-pfx))
                     stubs (when (activa? :1b) (stubs-for triples (if por-espacio? namespace own) kn))
                     pfx (context-prefix g prefix)
                     c (compiler/compile-vocab triples {:prefix pfx
                                                        :iri own
                                                        :known-vocabs (merge (:vocabs kn) (:vocabs stubs))
                                                        :known-relations (merge (:relations kn) (:relations stubs))})]]
           (do
             (when g (swap! grafos assoc (:ns c) g))
             {:graph g
              :context (:ns c)
              :statements (count ts)
              :propositions (:propositions c)
              :lost (:lost c)
              :text (:source-text c)
              :extra-sources (vec (concat (when nsc [(:source nsc)]) (:sources stubs)))})))))

(defn bridges
  "2c: un contexto `vocab.puentes` que dice `owl:sameAs` entre los nombres que un mismo IRI
   tiene en los contextos de `contexts` (leídos de sus declaraciones con el db `db`)."
  [db contexts]
  (let [names (translate/names-by-iri db (map :context contexts))
        pairs (for [[_ ns] (sort-by key names) :when (< 1 (count ns))
                    :let [[a & more] (sort ns)] b more]
                [a b])]
    (when (seq pairs)
      {:file "resources/kimun/vocab/puentes.clj"
       :text (str "(ns vocab.puentes\n  \"Puentes entre contextos (declarados por el traductor)\"\n  {:iri \"urn:kimun:puentes:\"}\n  (:require [vocab.owl :as owl]"
                  (str/join (for [c (sort (distinct (map :context contexts)))] (str "\n            [" c "]")))
                  "))\n\n"
                  (str/join "\n" (for [[a b] pairs] (str "(owl/sameAs " a " " b ")"))) "\n")})))

(def lecturas
  "Cada db que `read-db` devolvió, en orden: `{:contexts [nombres] :db db}`."
  (atom []))

(defn sources-of [contexts extra]
  (->> (concat (mapcat #(vocabulary/vocab-sources (str (:context %) ".clj") (:text %)) contexts)
               (mapcat :extra-sources contexts)
               extra)
       (reduce (fn [acc s] (if (some #(= (:file s) (:file %)) acc) acc (conj acc s))) [])))

(defn open-db [sources]
  (let [sess (session/open {:sources sources})]
    (try (:db (session/snapshot sess)) (finally (session/close! sess)))))

(defn read-db
  "`kimun.language-battery.translate/read-db` que además lee los contextos que el traductor
   creó, y con 2c los puentes."
  [contexts]
  (let [contexts (vec contexts)
        db (open-db (sources-of contexts nil))
        puente (when (activa? :2c) (bridges db contexts))
        db (if puente (open-db (sources-of contexts [puente])) db)]
    (swap! lecturas conj {:contexts (mapv :context contexts) :db db :texts (mapv :text contexts)
                          :extra (vec (distinct (concat (mapcat :extra-sources contexts) (when puente [puente]))))})
    db))

(alter-var-root #'translate/->propositions (constantly ->propositions))
(alter-var-root #'translate/read-db (constantly read-db))
