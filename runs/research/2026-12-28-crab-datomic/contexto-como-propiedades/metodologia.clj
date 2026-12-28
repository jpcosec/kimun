;; La metodología para resolver un choque, escrita como funciones puras sobre datos, y su prueba.
;; No es código del producto ni lo llama: es el prototipo de docs/v2/drafts/diseno-contexto-como-propiedades.md §4.
;;
;;   bb metodologia.clj HECHOS.edn        (HECHOS.edn: lo que guarda escribir.sh, proposiciones de kimun)
;;
;; Qué hace y qué no:
;;   - Los hechos del ejemplo 1 (la API de pagos) son proposiciones reales de kimun, leídas de HECHOS.edn.
;;     Los de los ejemplos 2 y 3 están escritos aquí, con la misma forma.
;;   - No corre SHACL. Una regla es aquí `{:id :hecho :dicha-en :relacion :max [:valor]}` («en este contexto, de un
;;     mismo A no puede haber más de :max hechos con esta relación [y este B]») y la cuenta la hace este script.
;;     `:hecho` es el id de la proposición que dice la regla: de ella se predica como de cualquier otro hecho.
;;   - No decide nada que la base no haya declarado: sin declaración, el choque queda pendiente.
;;
;; Cada caso imprime el choque como dato y termina con una comprobación. Sale con 1 si alguna falla.
(require '[clojure.edn :as edn] '[clojure.set :as set] '[clojure.string :as str] '[clojure.pprint :as pp])

;; ---------------------------------------------------------------- vocabulario que la base usa para declarar
(def subparte-de "vocab.skos/broader")              ; (subparte-de fino general)
(def deprecado "vocab.owl/deprecated")              ; (deprecado hecho true)
(def vale-hasta "vocab.prov/invalidatedAtTime")     ; (vale-hasta hecho fecha)
(def sobreescrito-por "vocab.dcterms/isReplacedBy") ; (sobreescrito-por viejo nuevo)
(def vale-mientras "contextos/vale-mientras")       ; (vale-mientras hecho otro-hecho)
(def precede "contextos/precede")                   ; (precede propiedad-que-pesa-más propiedad-que-pesa-menos)
(def absoluta "contextos/absoluta")                 ; (absoluta regla true|false): false = admite excepciones
(def de-kimun
  "Las relaciones que hablan de cómo está un hecho (vigencia) o de cómo se resuelve un choque. Lo demás que
   se predica de un hecho es de qué habla y cómo se dijo: su contexto."
  #{deprecado vale-hasta sobreescrito-por vale-mientras precede absoluta})

;; ---------------------------------------------------------------- lectura de una base (un vector de proposiciones)
(defn term [n] (when (map? n) (:term n)))
(defn pref [n] (when (map? n) (:proposition n)))
(defn valor [n] (cond (term n) (term n) (pref n) (str "prop:" (subs (pref n) 0 8))
                      (and (map? n) (:anchor n)) (get-in n [:anchor :path])
                      (and (map? n) (contains? n :literal)) (:literal n) :else n))
(defn por-id [base] (into {} (map (juxt :id identity)) base))
(defn sobre [base id] (filter #(= id (pref (:a %))) base))            ; lo que se predica de un hecho
(defn sobre-termino [base t] (filter #(= t (term (:a %))) base))      ; lo que se predica de un término

(defn generales
  "`c` y los contextos de los que es subparte, según lo que la base dice con `subparte-de`."
  [base c]
  (loop [seen #{} todo [c]]
    (if-let [x (peek todo)]
      (if (seen x) (recur seen (pop todo))
          (recur (conj seen x) (into (pop todo) (keep #(when (= subparte-de (:r %)) (term (:b %))) (sobre-termino base x)))))
      seen)))
(defn subpartes [base c]
  (into #{} (filter #(and (not= % c) (contains? (generales base %) c))) (distinct (map :context base))))

(defn extension [path] (second (re-find #"\.([A-Za-z0-9]+)$" (str path))))
(defn fuentes [p] (vec (sort (map :path (or (not-empty (:sources p)) (some-> (:source p) vector))))))

(defn indices
  "Las propiedades de un hecho: pares [dimensión valor]. `:libres` salen de campos que kimun ya guarda sin
   que nadie los pida; `:escritas` son proposiciones cuyo A es el hecho (cada una con su quién y su dónde)."
  [base p]
  {:libres (cond-> #{[:dicho-en (:context p)] [:origen (:how p)]}
             (get-in p [:at :file]) (conj [:declarado-en (get-in p [:at :file])])
             (:by p) (conj [(if (str/starts-with? (str (:by p)) "reading ") :lector :autor) (:by p)])
             (:cuando p) (conj [:dicho-desde (:cuando p)])
             true (into (map (fn [f] [:fuente f])) (fuentes p))
             true (into (keep (fn [f] (when-let [e (extension f)] [:lenguaje-de-la-fuente e]))) (fuentes p)))
   :escritas (into #{} (map (fn [q] [(:r q) (valor (:b q))])) (sobre base (:id p)))})

;; ---------------------------------------------------------------- paso 2: vigencia (la fecha indexa contextos)
(defn no-vigente
  "nil si `p` está vigente en `fecha`; si no, por qué: `{:por relación :segun id-de-la-declaración …}`.
   `vistos` corta ciclos (un hecho que vale mientras se diga otro que vale mientras se diga él)."
  ([base fecha p] (no-vigente base fecha p #{}))
  ([base fecha p vistos]
   (let [ids (por-id base)
         caido? (fn [id] (let [x (ids id)] (or (nil? x) (and (not (vistos id)) (no-vigente base fecha x (conj vistos (:id p)))))))]
     (or (when (and (:cuando p) (pos? (compare (:cuando p) fecha))) {:por :todavia-no-dicho :desde (:cuando p)})
         (some (fn [q]
                 (let [b (:b q) r (:r q) segun (subs (:id q) 0 8)]
                   (cond
                     (and (= r deprecado) (true? b)) {:por :deprecado :segun segun}
                     (and (= r vale-hasta) (not (pos? (compare (subs (str (valor b)) 0 10) (subs fecha 0 10)))))
                     {:por :vale-hasta :hasta (valor b) :segun segun}
                     (and (= r sobreescrito-por) (pref b) (not (caido? (pref b))))
                     {:por :sobreescrito-por :nuevo (subs (pref b) 0 8) :segun segun}
                     (and (= r vale-mientras) (pref b) (caido? (pref b)))
                     {:por :vale-mientras :ya-no-se-dice (subs (pref b) 0 8) :segun segun})))
               (sobre base (:id p)))))))

;; ---------------------------------------------------------------- pasos 1 y 3 a 6
(defn hecho-de [regla] {:id (:hecho regla) :cuando (:cuando regla)})   ; la regla, vista como el hecho que es
(defn declarado [base r regla] (first (filter #(and (= r (:r %)) (= (:hecho regla) (pref (:a %)))) base)))
(defn habla-de
  "Las propiedades escritas sobre la regla que dicen de qué habla (todo lo escrito sobre ella menos `de-kimun`).
   Un hecho cae bajo la regla si, además de valer en su contexto, las tiene todas."
  [base regla]
  (into #{} (remove (comp de-kimun first)) (:escritas (indices base (hecho-de regla)))))

(defn limite
  "El límite que rige en el contexto `d` para la relación de `regla` (dicha en un contexto más general o en
   `d` mismo), mirando si una subparte dice otra regla: `{:max n :estado … :por …}`."
  [base reglas fecha regla d]
  (let [cadena (generales base d)                                    ; d y lo que lo contiene
        finas (filter #(and (not= (:id %) (:id regla)) (= (:relacion %) (:relacion regla)) (= (:valor %) (:valor regla))
                            (contains? cadena (:dicha-en %))
                            (contains? (subpartes base (:dicha-en regla)) (:dicha-en %))
                            (not (no-vigente base fecha (hecho-de %))))
                      reglas)
        decl (declarado base absoluta regla)]
    (cond
      ;; regla absoluta: en una subparte no hay excepción que valga, haya o no otra regla ahí
      (and decl (true? (:b decl)) (not= d (:dicha-en regla)))
      (cond-> {:max (:max regla) :estado :violacion
               :por {:regla-absoluta (:id regla) :segun (subs (:id decl) 0 8)}}
        (seq finas) (assoc :otra-regla (:id (first finas))))
      (empty? finas) {:max (:max regla)}
      (nil? decl) {:max (:max regla) :otra-regla (:id (first finas)) :estado :pendiente
                   :falta (str "declarar si " (:id regla) " es absoluta o admite excepciones")}
      :else {:max (:max (first finas)) :estado :excepcion
             :por {:otra-regla (:id (first finas)) :dicha-en (:dicha-en (first finas)) :segun (subs (:id decl) 0 8)}})))

(defn gana-por-precedencia
  "El hecho que la base hace pesar sobre todos los demás, o nil. `(precede X Y)`: X e Y son valores de
   cualquier índice de un hecho (una fuente, un autor, un tema, un contexto)."
  [base hechos]
  (let [vals-de (fn [p] (set (map second (apply set/union (vals (indices base p))))))
        reglas (filter #(= precede (:r %)) base)
        pesa (fn [p q] (some (fn [d] (when (and (contains? (vals-de p) (valor (:a d))) (contains? (vals-de q) (valor (:b d)))
                                               (not (contains? (vals-de q) (valor (:a d)))))
                                       (subs (:id d) 0 8)))
                             reglas))
        ganadores (keep (fn [p] (let [otros (remove #(= (:id %) (:id p)) hechos)
                                      por (map #(pesa p %) otros)]
                                  (when (and (seq otros) (every? some? por) (not-any? #(pesa % p) otros))
                                    {:gana (subs (:id p) 0 8) :segun (vec (distinct por))})))
                        hechos)]
    (when (= 1 (count ganadores)) (first ganadores))))

(defn describe [base p]
  (let [{:keys [libres escritas]} (indices base p)]
    {:id (subs (:id p) 0 8) :dice (list (symbol (:r p)) (valor (:a p)) (valor (:b p)))
     :indices-libres (vec (sort-by pr-str libres)) :indices-escritos (vec (sort-by pr-str escritas))}))

(defn choques
  "Los choques de `regla` en `fecha`, uno por contexto y sujeto donde se pasa el límite. Sin choque, `[]`.
   Devuelve también `:retirados`: los hechos que no entraron a la cuenta por no estar vigentes."
  [base reglas fecha regla]
  (if-let [nv (no-vigente base fecha (hecho-de regla))]
    {:regla (:id regla) :regla-no-vigente nv :choques []}
    (let [c (:dicha-en regla)
          alc (habla-de base regla)
          usa? #(and (= (:relacion regla) (:r %)) (or (nil? (:valor regla)) (= (:valor regla) (valor (:b %)))))
          ambito (into (generales base c) (subpartes base c))
          fuera (atom [])
          candidatos (filter (fn [p] (and (usa? p)
                                          (or (set/subset? alc (:escritas (indices base p)))
                                              (do (when (contains? ambito (:context p))
                                                    (swap! fuera conj {:id (subs (:id p) 0 8)
                                                                       :no-tiene (vec (sort-by pr-str (set/difference alc (:escritas (indices base p)))))}))
                                                  false))))
                             base)
          retirados (atom [])
          res (for [d (cons c (sort (subpartes base c)))
                    :let [valen (generales base d)                         ; lo general vale en lo fino
                          aqui (filter #(contains? valen (:context %)) candidatos)
                          ;; en una subparte solo interesa lo que ella agrega: lo del general ya se juzgó arriba
                          aqui (if (= d c) aqui (filter (fn [p] (some #(= d (:context %)) aqui)) aqui))
                          lim (limite base reglas fecha regla d)]
                    [sujeto hs] (group-by (comp valor :a) aqui)
                    :let [vigentes (remove (fn [p] (when-let [nv (no-vigente base fecha p)]
                                                     (swap! retirados conj {:id (subs (:id p) 0 8) :no-vigente nv}) true))
                                           hs)]
                    :when (and (some #(= d (:context %)) vigentes) (> (count vigentes) (:max lim)))]
                (let [gana (when-not (:estado lim) (gana-por-precedencia base vigentes))
                      ds (map #(describe base %) vigentes)
                      todos (map #(into (set (:indices-libres %)) (:indices-escritos %)) ds)
                      comunes (apply set/intersection todos)
                      estado (cond (:estado lim) (:estado lim) gana :resuelto-por-precedencia :else :pendiente)]
                  (cond-> {:contexto d :sujeto sujeto :regla (:id regla) :regla-dicha-en c :regla-habla-de (vec (sort-by pr-str alc))
                           :incompatibilidad (str "a lo más " (:max lim) " de " (:relacion regla)
                                                  (when (:valor regla) (str " " (:valor regla))) "; vigentes " (count vigentes))
                           :hechos (vec ds)
                           :difieren-en (vec (sort-by pr-str (distinct (map first (remove comunes (apply set/union todos))))))
                           :estado estado}
                    (:por lim) (assoc :por (:por lim))
                    (:falta lim) (assoc :falta (:falta lim))
                    (:otra-regla lim) (assoc :otra-regla (:otra-regla lim))
                    gana (assoc :por gana)
                    (= :violacion estado)
                    (assoc :salidas [:corregir :revisar-contextos :deprecar-la-regla])
                    (= :pendiente estado)
                    (assoc :salidas (cond-> [:revisar-contextos :corregir :deprecar :declarar-precedencia]
                                      (not= d c) (conj :declarar-la-regla-de-la-subparte))))))]
      (let [res (vec res)]
        (cond-> {:regla (:id regla) :choques res :retirados (vec (distinct @retirados))}
          (seq alc) (assoc :regla-habla-de (vec (sort-by pr-str alc))
                           :fuera-del-contexto-de-la-regla (vec (distinct @fuera))))))))

;; ---------------------------------------------------------------- la prueba
(def fallas (atom 0))
(defn caso [nombre esperado resultado]
  (println) (println "###" nombre)
  (pp/pprint resultado)
  (let [obtenido (if (:regla-no-vigente resultado) [:regla-no-vigente]
                     (mapv (juxt :contexto :estado) (:choques resultado)))
        ok (= esperado obtenido)]
    (when-not ok (swap! fallas inc))
    (println (if ok "PASA" "FALLA") "| esperado" (pr-str esperado) "| obtenido" (pr-str obtenido))))
(defn sin [base & rels] (vec (remove #(contains? (set rels) (:r %)) base)))
(defn solo
  "La base sin el archivo de índices (contexto `contextos`), más las proposiciones de ese archivo con relación en `rels`."
  [base & rels]
  (vec (filter #(or (not= "contextos" (:context %)) (contains? (set rels) (:r %))) base)))

;; -------- Ejemplo 1: la API de pagos, segunda publicación (proposiciones reales de kimun)
(let [base (edn/read-string (slurp (first *command-line-args*)))
      forma (first (filter #(and (= "qa" (:context %)) (= "qa/ModoUnico" (term (:a %))) (= "vocab.sh/NodeShape" (term (:b %)))) base))
      _ (assert forma "la regla qa/ModoUnico no está en HECHOS.edn")
      regla {:id "qa/ModoUnico" :hecho (:id forma) :dicha-en "qa" :relacion "despliegue/modo-de-autenticacion" :max 1}
      de-la-regla? #(= (:id forma) (pref (:a %)))
      tema "vocab.dcterms/subject"
      hoy "2026-12-28"]
  (println "# Ejemplo 1. La API de pagos (segunda publicación):" (count base) "proposiciones de kimun;"
           "la regla qa/ModoUnico está dicha en qa (" (subs (:id forma) 0 8) ")")
  (caso "1a. La base no declara nada: el choque queda pendiente, con lo que distingue a los dos hechos"
        [["qa" :pendiente]]
        (choques (solo base) [regla] hoy regla))
  (caso "1b. La base dice que qa y produccion son subpartes de despliegue: sigue pendiente; Producción no participa"
        [["qa" :pendiente]]
        (choques (solo base subparte-de) [regla] hoy regla))
  (caso "1c. Salida «declarar precedencia»: la base dice que config/qa.yaml pesa más que README.md"
        [["qa" :resuelto-por-precedencia]]
        (choques (solo base subparte-de precede) [regla] hoy regla))
  (caso "1d. Salida «deprecar»: lo del README fue sobreescrito por lo de la configuración; no hay choque"
        []
        (choques (solo base subparte-de sobreescrito-por) [regla] hoy regla))
  (caso "1g. Salida «revisar contextos»: alguien escribe que lo del README habla de la documentación y lo de la configuración de lo desplegado, y que la regla habla de lo desplegado; lo del README no cae bajo la regla y no hay choque"
        []
        (choques (solo base subparte-de tema) [regla] hoy regla))
  (caso "1h. Los mismos índices sobre los dos hechos, sin decir de qué habla la regla: el choque sigue, y ahora dice en qué difieren"
        [["qa" :pendiente]]
        (choques (vec (remove de-la-regla? (solo base subparte-de tema))) [regla] hoy regla))
  (caso "1e. Lo mismo, preguntado como estaba el 2026-12-01 con «vale hasta el 2026-12-02»: el choque estaba"
        [["qa" :pendiente]]
        (choques (solo base subparte-de vale-hasta) [regla] "2026-12-01" regla))
  (caso "1f. Y preguntado hoy: lo del README dejó de valer el 2026-12-02; no hay choque"
        []
        (choques (solo base subparte-de vale-hasta) [regla] hoy regla)))

;; -------- Ejemplo 2: «no dejamos cosas hardcodeadas» (hechos escritos aquí, con la forma de kimun)
(let [p (fn [id r a b ctx & {:as m}] (merge {:id id :r r :a a :b b :context ctx :how :declared :by "jp"} m))
      t (fn [s] {:term s})
      hechos [(p "aaaa0001x" subparte-de (t "codigo.fixtures") (t "codigo") "ontologia")
              (p "aaaa0002x" subparte-de (t "codigo.pagos") (t "codigo") "ontologia")
              (p "bbbb0001x" "codigo/hardcodea" (t "fixtures/pago.json") (t "url-del-banco") "codigo.fixtures"
                 :how :observed :by "reading kimun/codigo.clj:12" :source {:path "fixtures/pago.json"})
              (p "bbbb0002x" "codigo/hardcodea" (t "pagos/cliente.py") (t "url-del-banco") "codigo.pagos"
                 :how :observed :by "reading kimun/codigo.clj:12" :source {:path "pagos/cliente.py"})]
      general {:id "codigo/SinHardcode" :hecho "9999aaaax" :dicha-en "codigo" :relacion "codigo/hardcodea" :max 0}
      fina {:id "codigo.fixtures/DatosDePrueba" :hecho "9999bbbbx" :dicha-en "codigo.fixtures" :relacion "codigo/hardcodea" :max 1000}
      reglas [general fina]
      es-absoluta (p "cccc0001x" absoluta {:proposition "9999aaaax"} true "ontologia")
      admite (p "cccc0002x" absoluta {:proposition "9999aaaax"} false "ontologia")
      hoy "2026-12-28"]
  (println) (println "# Ejemplo 2. «No dejamos cosas hardcodeadas»: regla general en `codigo`; en la subparte `codigo.fixtures` hay otra regla")
  (caso "2a. La base declara la regla absoluta: lo de cada subparte es una violación, aunque en una haya otra regla"
        [["codigo.fixtures" :violacion] ["codigo.pagos" :violacion]]
        (choques (conj hechos es-absoluta) reglas hoy general))
  (caso "2b. La base declara que admite excepciones: en `codigo.fixtures` rige la otra regla; `codigo.pagos` no tiene otra y sigue en choque"
        [["codigo.pagos" :pendiente]]
        (choques (conj hechos admite) reglas hoy general))
  (caso "2c. La base no declara nada: no se elige; el choque de la subparte queda pendiente y dice qué falta declarar"
        [["codigo.fixtures" :pendiente] ["codigo.pagos" :pendiente]]
        (choques hechos reglas hoy general)))

;; -------- Ejemplo 3: una regla deprecada por fecha
(let [p (fn [id r a b ctx & {:as m}] (merge {:id id :r r :a a :b b :context ctx :how :declared :by "jp"} m))
      t (fn [s] {:term s})
      usa-moment (p "dddd0001x" "frontend/usa" (t "frontend") (t "moment") "frontend" :cuando "2025-03-10")
      usa-datefns (p "dddd0002x" "frontend/usa" (t "calendario") (t "date-fns") "frontend" :cuando "2026-07-01"
                     :how :observed :by "reading kimun/frontend.clj:8" :source {:path "src/Calendario.jsx"})
      ;; la regla vieja como cosa dicha: tiene id, autor y fecha, y de ella se predica la vigencia
      vieja (p "eeee0001x" "vocab.rdf/type" (t "frontend/FechasConMoment") (t "vocab.sh/NodeShape") "frontend" :cuando "2025-03-10")
      regla {:id "frontend/FechasConMoment" :hecho "eeee0001x" :cuando "2025-03-10" :dicha-en "frontend" :relacion "frontend/usa" :valor "date-fns" :max 0}
      fin-moment (p "ffff0001x" vale-hasta {:proposition "dddd0001x"} {:literal "2026-06-01" :datatype "xsd:date"} "frontend")
      mientras (p "ffff0002x" vale-mientras {:proposition "eeee0001x"} {:proposition "dddd0001x"} "frontend")
      hasta (p "ffff0003x" vale-hasta {:proposition "eeee0001x"} {:literal "2026-06-01" :datatype "xsd:date"} "frontend")
      depr (p "ffff0004x" deprecado {:proposition "eeee0001x"} true "frontend")
      base [usa-moment usa-datefns vieja]]
  (println) (println "# Ejemplo 3. «Las fechas se formatean con moment» (regla de `frontend`, dicha el 2025-03-10); el 2026-07-01 un componente usa date-fns")
  (caso "3a. Sin índice de vigencia: el componente choca con la regla vieja"
        [["frontend" :pendiente]]
        (choques base [regla] "2026-12-28" regla))
  (caso "3b. «Vale mientras usemos moment», y moment dejó de usarse el 2026-06-01: la regla ya no rige"
        [:regla-no-vigente]
        (choques (conj base fin-moment mientras) [regla] "2026-12-28" regla))
  (caso "3c. «Vale hasta el 2026-06-01»: preguntado hoy, la regla ya no rige"
        [:regla-no-vigente]
        (choques (conj base hasta) [regla] "2026-12-28" regla))
  (caso "3d. La misma base, preguntada como estaba el 2026-05-01: la regla regía y nadie usaba date-fns todavía"
        []
        (choques (conj base hasta) [regla] "2026-05-01" regla))
  (caso "3e. «Deprecada», sin fecha: no rige"
        [:regla-no-vigente]
        (choques (conj base depr) [regla] "2026-12-28" regla)))

(println)
(println (if (zero? @fallas) "TODOS LOS CASOS PASAN" (str @fallas " CASOS FALLAN")))
(System/exit (if (zero? @fallas) 0 1))
