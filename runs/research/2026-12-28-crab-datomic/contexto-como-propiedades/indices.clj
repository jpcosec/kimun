;; Qué índices de contexto trae hoy cada proposición sin que nadie los pida.
;; No toca el producto: abre el proyecto en memoria, toma el db de la sesión y cuenta campos.
;;
;;   bb --config <repo>/bb.edn indices.clj PROYECTO      (con candado y tope: ver indices.sh)
;;
;; Secciones:
;;   A  los campos de una proposición y en cuántas está cada uno, por origen (:how)
;;   B  quién (:by): autor escrito, lector, nadie
;;   C  de dónde: archivo de la declaración, fuente leída, parte anclada, huella
;;   D  cómo se dice: lenguaje de la fuente (solo deducible de la extensión), idioma (literal con lengua)
;;   E  cuándo: qué fecha trae una proposición; qué relaciones hablan de vigencia
;;   F  hechos sobre hechos y hechos sobre contextos (lo que haría falta para indexar a mano)
;;   G  lo que se guarda de un contexto
(require '[babashka.fs :as fs]
         '[clojure.string :as str]
         '[kimun.project-session.interface :as ps]
         '[kimun.session.interface.session :as session]
         '[kimun.vocabulary.interface.vocabulary :as grammar])

(def proyecto (str (fs/canonicalize (first *command-line-args*))))
(defn say [& xs] (apply println xs) (flush))
(defn pct [n total] (if (zero? total) "-" (str n " (" (format "%.1f" (* 100.0 (/ n total))) " %)")))
(defn ext [path] (let [e (fs/extension (str path))] (if (str/blank? e) "(sin extensión)" e)))
(defn anchor-of [n] (when (and (map? n) (:anchor n)) (:anchor n)))
(defn prop-ref? [n] (boolean (and (map? n) (:proposition n))))
(defn term-of [n] (when (and (map? n) (contains? n :term)) (str (:term n))))
(defn literal? [n] (boolean (and (map? n) (contains? n :literal))))
(defn by-kind [p] (let [b (:by p)] (cond (nil? b) "nadie (nil)" (str/starts-with? (str b) "reading ") "un lector (reading archivo:línea)" :else "un autor escrito")))

(let [s (:session (ps/open-project-session proyecto {:memory true}))]
  (try
    (let [db (:db (session/snapshot s))
          props (:propositions db)
          g-db (grammar/grammar-db)
          vocabs (into #{} (keep (fn [[c m]] (when (str/starts-with? (str (get-in m [:at :file])) "resources/kimun/vocab/") (str c))))
                       (merge (:contexts g-db) (:contexts db)))
          grupo (fn [p] (let [c (str (:context p))]
                          (cond (vocabs c) :vocabulario (str/starts-with? c "kimun.") :kimun :else :proyecto)))
          por-grupo (group-by grupo props)
          propias (vec (:proyecto por-grupo))
          n (count props) m (count propias)
          all-ctx (into (sorted-set) (map (comp str :context)) props)]
      (say "proyecto:" proyecto)
      (say "proposiciones:" n "| en contextos del proyecto:" m
           "| en vocabularios que kimun trae:" (count (:vocabulario por-grupo))
           "| en contextos kimun.*:" (count (:kimun por-grupo)))
      (say "contextos del proyecto:" (pr-str (vec (sort (distinct (map (comp str :context) propias))))))

      (say)
      (say "## A. Campos de una proposición")
      (say "campos que aparecen en alguna proposición (todas):" (pr-str (vec (sort (distinct (mapcat keys props))))))
      (say "origen (:how), todas:" (pr-str (into (sorted-map) (frequencies (map :how props))))
           "| del proyecto:" (pr-str (into (sorted-map) (frequencies (map :how propias)))))
      (say "| campo | en todas (" n ") | en las del proyecto (" m ") |")
      (say "|---|---|---|")
      (doseq [k (sort (distinct (mapcat keys props)))]
        (let [has #(some? (get % k))]
          (say "|" k "|" (pct (count (filter has props)) n) "|" (pct (count (filter has propias)) m) "|")))

      (say)
      (say "## B. Quién")
      (say "| :by | todas | del proyecto |")
      (say "|---|---|---|")
      (doseq [k ["un autor escrito" "un lector (reading archivo:línea)" "nadie (nil)"]]
        (say "|" k "|" (pct (count (filter #(= k (by-kind %)) props)) n) "|" (pct (count (filter #(= k (by-kind %)) propias)) m) "|"))
      (say "autores escritos distintos:" (pr-str (vec (sort (distinct (keep #(when (= "un autor escrito" (by-kind %)) (:by %)) props))))))
      (say ":how por :by, del proyecto:" (pr-str (into (sorted-map) (frequencies (map (juxt :how by-kind) propias)))))

      (say)
      (say "## C. De dónde")
      (let [obs (filter #(= :observed (:how %)) propias)
            srcs (fn [p] (or (not-empty (:sources p)) (some-> (:source p) vector)))
            anc (filter #(or (anchor-of (:a %)) (anchor-of (:b %))) propias)
            ancs (keep #(or (anchor-of (:a %)) (anchor-of (:b %))) propias)]
        (say "con archivo y línea de la declaración (:at):" (pct (count (filter #(and (get-in % [:at :file]) (get-in % [:at :line])) propias)) m))
        (say "leídas de una fuente (:how :observed):" (count obs)
             "| con la fuente nombrada (:source):" (count (filter :source obs))
             "| con más de una fuente (:sources):" (count (filter #(< 1 (count (srcs %))) obs)))
        (say "claves de una fuente (:source):" (pr-str (vec (sort (distinct (mapcat keys (mapcat srcs obs)))))))
        (say "con una parte anclada como A o B:" (count anc)
             "| con localizador dentro del archivo (no el archivo entero):" (count (filter (comp seq :locator) ancs))
             "| archivos anclados distintos:" (count (distinct (map :path ancs))))
        (say "claves de una parte anclada:" (pr-str (vec (sort (distinct (mapcat keys ancs))))))
        (say "con huella de la parte leída (:fingerprint):" (count (filter :fingerprint propias)))
        (say "escritas en más de un lugar (:also-at):" (count (filter (comp seq :also-at) propias))
             "| claves de una entrada de :also-at:" (pr-str (vec (sort (distinct (mapcat keys (mapcat :also-at propias)))))))

        (say)
        (say "## D. Cómo se dice")
        (say "campo de la proposición que nombre el lenguaje, el idioma o el canal de la fuente: ninguno (ver la lista de campos de A)")
        (say "extensión del archivo de la declaración (:at :file), del proyecto:"
             (pr-str (into (sorted-map) (frequencies (map #(ext (get-in % [:at :file])) (filter #(get-in % [:at :file]) propias))))))
        (say "extensión de la fuente leída (:source/:sources), del proyecto:"
             (pr-str (into (sorted-map) (frequencies (map (comp ext :path) (mapcat srcs obs))))))
        (say "extensión del archivo de la parte anclada, del proyecto:"
             (pr-str (into (sorted-map) (frequencies (map (comp ext :path) ancs)))))
        (let [lits (filter literal? (mapcat (juxt :a :b) props))
              lits-p (filter literal? (mapcat (juxt :a :b) propias))]
          (say "valores literales:" (count lits) "| con lengua (:lang):" (count (filter :lang lits))
               (pr-str (into (sorted-map) (frequencies (keep :lang lits))))
               "| del proyecto:" (count lits-p) "con lengua:" (count (filter :lang lits-p)))
          (say)
          (say "## E. Cuándo")
          (say "campos de fecha en una proposición: ninguno (ver A); :at es {:file :line}:"
               (pr-str (into (sorted-map) (frequencies (map #(vec (sort (keys (or (:at %) {})))) props)))))
          (say "literales con tipo de fecha:" (pr-str (into (sorted-map) (frequencies (keep #(when (re-find #"date|time" (str (:datatype %))) (:datatype %)) lits)))))))
      (let [vig #"(?i)deprecat|valid|supersed|invalidat|replac|until|hasta|vigen|obsolet|expir|sobreescri"
            rels (frequencies (map :r props))
            hits (filter #(re-find vig (key %)) rels)
            hits-p (filter #(re-find vig (:r %)) propias)]
        (say "relaciones cuyo nombre habla de vigencia (deprecat, valid, supersed, invalidat, replac, until, hasta, vigen, obsolet, expir, sobreescri), con sus usos:"
             (pr-str (into (sorted-map) hits)))
        (say "de esos usos, en contextos del proyecto:" (count hits-p)
             (pr-str (into (sorted-map) (frequencies (map (juxt :context :r) hits-p)))))
        (say "relaciones declaradas (no usos) con esos nombres:" (pr-str (vec (sort (filter #(re-find vig %) (keys (:relations db)))))))
        (say "proposiciones que reemplazan a otra (:replaces, propio o en :also-at):"
             (count (filter #(or (:replaces %) (some :replaces (:also-at %))) props))))

      (say)
      (say "## F. Hechos sobre hechos y sobre contextos")
      (say "proposiciones cuyo A es otra proposición:" (count (filter (comp prop-ref? :a) props))
           "| cuyo B es otra proposición:" (count (filter (comp prop-ref? :b) props))
           "| del proyecto:" (count (filter #(or (prop-ref? (:a %)) (prop-ref? (:b %))) propias)))
      (say "relaciones de esas:" (pr-str (into (sorted-map) (frequencies (map :r (filter #(or (prop-ref? (:a %)) (prop-ref? (:b %))) props))))))
      (say "proposiciones cuyo A o B es un término con el nombre de un contexto con hechos:"
           (count (filter #(or (all-ctx (term-of (:a %))) (all-ctx (term-of (:b %)))) props)))

      (say)
      (say "## G. Lo que se guarda de un contexto")
      (say "contextos con hechos:" (count all-ctx) "| con ficha en (:contexts db):" (count (filter (set (keys (:contexts db))) all-ctx))
           "| claves de una ficha:" (pr-str (vec (sort (distinct (mapcat keys (vals (:contexts db))))))))
      (say)
      (say "fin"))
    (finally (session/close! s))))
