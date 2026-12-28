;; Paso 2. Solo Datomic Local y los datos de extraer.clj; no carga código de kimun.
;;   clojure -J-Xmx2g -Sdeps '{:paths ["<este dir>/txfn"] :deps {com.datomic/local {:mvn/version "1.0.301"}}}' \
;;     -M medir.clj <fase> OUT consultas.edn
;; Fases, cada una en su JVM:
;;   hoy       lee OUT/actual, la base que graph-store escribe hoy (tres publicaciones)
;;   cargar    crea OUT/crab con el esquema propuesto y mide lectura, tiempo, especulación y cabeza
;;   reabrir   abre OUT/crab en un proceso nuevo
;;   bordes    límites, tupla, :db/ensure y noHistory, en bases de descarte
;;   bordes2   noHistory otra vez, tras cerrar y abrir
(require '[clojure.edn :as edn]
         '[clojure.string :as str]
         '[clojure.java.shell :as sh]
         '[datomic.client.api :as d])

(def phase (nth *command-line-args* 0))
(def out (nth *command-line-args* 1))
(def queries (some-> (nth *command-line-args* 2 nil) slurp edn/read-string))

(defn ms-since [t] (/ (Math/round (/ (- (System/nanoTime) t) 1e5)) 10.0))
(defmacro timed [& body] `(let [t# (System/nanoTime) r# (do ~@body)] [r# (ms-since t#)]))
(defn times [n f] (mapv (fn [_] (second (timed (f)))) (range n)))
(defn say [& xs] (apply println xs) (flush))
(defn du [dir] (first (str/split (:out (sh/sh "du" "-sh" dir)) #"\s+")))
(defn heap-mb []
  (System/gc)
  (let [r (Runtime/getRuntime)] (quot (- (.totalMemory r) (.freeMemory r)) (* 1024 1024))))
(defn err-of [f]
  (try (f) :ok
       (catch Throwable e
         (let [chain (take-while some? (iterate ex-cause e))]
           {:error (str/join " <- " (distinct (map #(subs (str (ex-message %)) 0 (min 300 (count (str (ex-message %))))) chain)))
            :data (select-keys (or (some ex-data chain) {}) [:cognitect.anomalies/category :db/error])}))))
(defn sha [s]
  (let [md (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %) (.digest md (.getBytes (str s) "UTF-8"))))))
(defn client [dir] (d/client {:server-type :datomic-local :system "kimun" :storage-dir dir}))
(defn q [query & args] (d/q {:query query :args (vec args) :limit -1}))
(defn rows [r] (set (map vec r)))
(defn tx! [conn data] (d/transact conn {:tx-data (vec data)}))
(defn schema [specs]
  (vec (for [[ident type & flags] specs]
         (cond-> {:db/ident ident
                  :db/valueType (keyword "db.type" (name type))
                  :db/cardinality (if (some #{:many} flags) :db.cardinality/many :db.cardinality/one)}
           (some #{:identity} flags) (assoc :db/unique :db.unique/identity)
           (some #{:value} flags) (assoc :db/unique :db.unique/value)
           (some #{:no-history} flags) (assoc :db/noHistory true)))))

(defn run-queries
  "Corre la forma `form` de cada consulta sobre `db` y compara con lo que contestó graph-query."
  [db expected form]
  (doseq [[k0 qs] (sort-by key queries)
          :let [k k0]
          :let [query (or (get qs form) (when (= :hoy form) (:vista qs)))
                inputs (or (get qs (keyword (str (name form) "-inputs")))
                           (when (and (= :hoy form) (not (:hoy qs))) (:vista-inputs qs)))]
          :when query]
    (let [run #(try (rows (apply q query db inputs)) (catch Throwable e {:error (ex-message e)}))
          r (run)
          t (times 3 run)
          k (or (:como qs) k)
          exp (get-in expected [k :rows])]
      (say (format "  %-19s %-7s filas %5s  iguales %-5s  ms %s   (graph-query: %s filas, ms %s)"
                   (name k0) (name form) (if (map? r) (str r) (count r)) (= r exp) (pr-str t)
                   (count exp) (pr-str (get-in expected [k :ms])))))))

;; ---------------------------------------------------------------------------
(defn fase-hoy []
  (let [expected (edn/read-string (slurp (str out "/expected.edn")))
        [conn t-conn] (timed (d/connect (client (str out "/actual")) {:db-name "main"}))
        db (d/db conn)
        stats (d/db-stats db)
        pubs (sort (q '[:find ?tx ?h :where [?tx :pub/head ?h]] db))]
    (say "connect ms" t-conn "· du" (du (str out "/actual")) "· datoms" (:datoms stats))
    (say "datoms por atributo:" (pr-str (into (sorted-map) (:attrs stats))))
    (say "transacciones con :pub/head:" (pr-str pubs))
    (say "atributos de la transacción de una publicación:"
         (pr-str (d/pull db '[*] (ffirst pubs))))
    (let [txs (q '[:find ?tx ?inst :where [?tx :db/txInstant ?inst]] db)]
      (say "transacciones en total:" (count txs)))
    (say "proposiciones (con :prop/r):" (ffirst (q '[:find (count ?p) :where [?p :prop/r]] db))
         "· con :prop/extra-edn:" (or (ffirst (q '[:find (count ?p) :where [?p :prop/extra-edn]] db)) 0)
         "· anchorings:" (ffirst (q '[:find (count ?a) :where [?a :anchoring/id]] db))
         "· con :anchoring/extra-edn:" (or (ffirst (q '[:find (count ?a) :where [?a :anchoring/extra-edn]] db)) 0))
    (let [extra (map second (q '[:find ?p ?x :where [?p :prop/extra-edn ?x]] db))]
      (say "claves dentro de :prop/extra-edn:"
           (pr-str (frequencies (mapcat #(let [{s :set dl :del} (edn/read-string %)] (concat (keys s) (map (fn [k] [:del k]) dl))) extra)))))
    (let [blobs (q '[:find ?id ?t :where [?b :blob/id ?id] [?b :blob/text ?t]] db)]
      (say "blobs:" (count blobs) "trozos," (reduce + (map (comp count second) blobs)) "caracteres"))
    (say "consultas directas contra la base en disco de hoy (forma :hoy, o :vista tal cual):")
    (run-queries db expected :hoy)
    ;; A4: lo que queda de una proposición quitada
    (let [[t1 t2 t3] (map first pubs)
          half '[:find (count ?p) :where [?p :prop/id] (not [?p :prop/r])]
          at (fn [t] (d/as-of db t))]
      (say "tx de las publicaciones:" t1 t2 t3)
      (say "entidades con :prop/id y sin :prop/r — tras pub 1:" (or (ffirst (q half (at t1))) 0)
           "· tras pub 2 (se quitó un archivo):" (or (ffirst (q half (at t2))) 0)
           "· tras pub 3 (volvió):" (or (ffirst (q half db)) 0))
      (say "  qué atributos le quedan a una:"
           (pr-str (d/pull (at t2) '[*] (ffirst (q '[:find ?p :where [?p :prop/id] (not [?p :prop/r])] (at t2))))))
      ;; B2 con el esquema de hoy
      (let [h (d/history db)
            diff '[:find ?id ?added :in $ ?lo ?hi
                   :where [?p :prop/r _ ?tx ?added] [(< ?lo ?tx)] [(<= ?tx ?hi)]
                   [?p :prop/id ?id]]
            [r12 ms12] (timed (rows (q diff h t1 t2)))
            [r23 ms23] (timed (rows (q diff h t2 t3)))]
        (say "history, altas y bajas de :prop/r entre pub 1 y pub 2:" (pr-str (frequencies (map second r12))) "ms" ms12)
        (say "history, entre pub 2 y pub 3:" (pr-str (frequencies (map second r23))) "ms" ms23)
        (say "  (cuántas transacciones hay entre pub 1 y pub 2:"
             (count (q '[:find ?tx :in $ ?lo ?hi :where [?tx :db/txInstant] [(< ?lo ?tx)] [(<= ?tx ?hi)]] db t1 t2)) ")")))
    (say "heap usado MB" (heap-mb))))

;; ---------------------------------------------------------------------------
;; El esquema propuesto

(def crab-schema
  (schema
   [[:entity/id :string :identity] [:entity/kind :keyword]
    [:term/name :string] [:anchor/path :string] [:anchor/locator-edn :string]
    [:files/pattern :string] [:generated/path :string]
    [:literal/lexical :string] [:literal/datatype :string] [:literal/lang :string]
    ;; D1, D2: la relación y el contexto son la misma entidad que su término
    [:rel/name :string :identity] [:rel/doc :string] [:rel/kind :keyword] [:rel/context :ref]
    [:context/name :string :identity] [:context/iri :string] [:context/parent :ref]
    ;; D4: regla de transporte como dato
    [:transport/id :string :identity] [:transport/from :ref] [:transport/to :ref] [:transport/relation :ref]
    ;; D3: RAB aparte
    [:rab/id :string :identity] [:rab/r :ref] [:rab/a :ref] [:rab/b :ref]
    ;; CRAB
    [:prop/id :string :identity] [:prop/r :ref] [:prop/a :ref] [:prop/b :ref] [:prop/context :ref]
    [:prop/rab :ref] [:prop/seq :long] [:prop/source :ref]
    [:proposition/how :keyword] [:proposition/by :string]
    ;; D7: fuente, revisión, ocurrencia
    [:source/path :string :identity]
    [:revision/id :string :identity] [:revision/source :ref] [:revision/root :string]
    [:occurrence/id :string :identity] [:occurrence/revision :ref] [:occurrence/line :long]
    [:anchoring/id :string :identity] [:anchoring/prop :ref] [:anchoring/occurrence :ref]
    [:anchoring/file :string] [:anchoring/line :long] [:anchoring/how :keyword] [:anchoring/by :string]
    ;; A3, B1: la cabeza y la publicación
    [:head/key :string :identity] [:head/t :long] [:head/batch :string]
    [:pub/batch :string :value] [:pub/head :string] [:pub/files-root :string] [:pub/rules :string]
    [:pub/by :string] [:pub/why :string] [:pub/activity :string]]))

(def tuple-schema
  [{:db/ident :rab/rab :db/valueType :db.type/tuple :db/tupleAttrs [:rab/r :rab/a :rab/b]
    :db/cardinality :db.cardinality/one :db/unique :db.unique/identity}])

(def node-attrs [:entity/id :entity/kind :term/name :anchor/path :anchor/locator-edn :files/pattern
                 :generated/path :literal/lexical :literal/datatype :literal/lang])

(defn fit [s] (if (and (string? s) (< 4096 (count s))) (subs s 0 4096) s))

(defn build
  "Las fases de ops del esquema propuesto para las proposiciones `ps` (mapas del núcleo), con
   `tx` los mapas de datom-mapping (de donde salen las entidades nodo y el id de cada a y b)."
  [{:keys [tx relations contexts]} ps rev]
  (let [by-prop (into {} (for [m tx :when (:prop/id m)] [(:prop/id m) m]))
        nodes (for [m tx :when (and (:entity/id m) (not (:prop/id m)))]
                (update-vals (select-keys m node-attrs) fit))
        rel-names (into (set (keys relations)) (map :r ps))
        ctx-names (into (set (keys contexts)) (concat (keep :context ps) (keep :context (vals relations))))
        roots (set (keep #(let [i (.lastIndexOf ^String % ".")] (when (pos? i) (subs % 0 i))) ctx-names))
        ctx-all (into ctx-names roots)
        term (fn [n] {:entity/id (str "term:" n) :entity/kind :term :term/name n})
        ctx-stubs (for [c ctx-all] (assoc (term c) :context/name c))
        rel-stubs (for [r rel-names] (assoc (term r) :rel/name r))
        ctxs (for [c ctx-all
                   :let [i (.lastIndexOf ^String c ".")
                         parent (when (pos? i) (subs c 0 i))]]
               (cond-> {:context/name c}
                 (get-in contexts [c :iri]) (assoc :context/iri (get-in contexts [c :iri]))
                 parent (assoc :context/parent [:context/name parent])))
        rels (for [r rel-names :let [m (get relations r)]]
               (cond-> {:rel/name r}
                 (:doc m) (assoc :rel/doc (fit (:doc m)))
                 (:kind m) (assoc :rel/kind (:kind m))
                 (:context m) (assoc :rel/context [:context/name (:context m)])))
        file-of (fn [p] (or (get-in p [:at :file]) (get-in p [:source :path])))
        files (set (keep file-of ps))
        sources (for [f files] {:source/path f})
        revisions (for [f files] {:revision/id (str f "@" rev) :revision/source [:source/path f]
                                  :revision/root (sha (str f rev))})
        prop-stubs (for [p ps] {:entity/id (str "prop:" (:id p)) :entity/kind :proposition :prop/id (:id p)})
        rab-of (fn [p] (let [m (by-prop (:id p))] (sha (pr-str [(:r p) (second (:prop/a m)) (second (:prop/b m))]))))
        rabs (vals (into {} (for [p ps :let [m (by-prop (:id p))]]
                              [(rab-of p) {:rab/id (rab-of p) :rab/r [:rel/name (:r p)]
                                           :rab/a (:prop/a m) :rab/b (:prop/b m)}])))
        occ-id (fn [p] (str (get-in p [:at :file]) ":" (get-in p [:at :line]) "@" rev))
        occs (vals (into {} (for [p ps :when (get-in p [:at :file])]
                              [(occ-id p) (cond-> {:occurrence/id (occ-id p)
                                                   :occurrence/revision [:revision/id (str (get-in p [:at :file]) "@" rev)]}
                                            (integer? (get-in p [:at :line])) (assoc :occurrence/line (long (get-in p [:at :line]))))])))
        props (map-indexed
               (fn [i p]
                 (let [m (by-prop (:id p))]
                   (cond-> {:prop/id (:id p) :prop/r [:rel/name (:r p)] :prop/a (:prop/a m) :prop/b (:prop/b m)
                            :prop/rab [:rab/id (rab-of p)] :prop/seq (long i) :proposition/how (:how p)}
                     (:context p) (assoc :prop/context [:context/name (:context p)])
                     (file-of p) (assoc :prop/source [:source/path (file-of p)])
                     (:by p) (assoc :proposition/by (str (:by p))))))
               ps)
        anchorings (for [p ps :when (get-in p [:at :file])]
                     (cond-> {:anchoring/id (str (:id p) "#0") :anchoring/prop [:prop/id (:id p)]
                              :anchoring/occurrence [:occurrence/id (occ-id p)]
                              :anchoring/file (get-in p [:at :file]) :anchoring/how (:how p)}
                       (integer? (get-in p [:at :line])) (assoc :anchoring/line (long (get-in p [:at :line])))
                       (:by p) (assoc :anchoring/by (str (:by p)))))]
    {:long-strings (count (filter #(and (string? %) (< 4096 (count %))) (mapcat vals (filter :entity/id tx))))
     :phases [(concat nodes ctx-stubs rel-stubs sources prop-stubs)
              (concat ctxs rels revisions)
              (concat rabs occs)
              props
              anchorings]
     :counts {:nodes (count nodes) :contexts (count ctx-all) :contexts-synthetic (count (remove ctx-names roots))
              :relations (count rel-names) :sources (count files) :rabs (count rabs) :occurrences (count occs)
              :props (count ps) :anchorings (count anchorings)}}))

(defn load-phases! [conn phases]
  (reduce + (for [ph phases, batch (partition-all 4000 ph)]
              (count (:tx-data (tx! conn batch))))))

(defn publish!
  "Una publicación en una transacción: `ops`, lo que dice la transacción (B1) y la cabeza movida
   con :db/cas (A3). Devuelve `{:t :datoms :ms}`."
  [conn n ops {:keys [expect by why]}]
  (let [basis (:t (d/db conn))
        marker {:db/id "datomic.tx" :pub/batch (str "batch-" n) :pub/head (str "head-" n)
                :pub/files-root (str "root-" n) :pub/rules (str "rules-" n)
                :pub/by by :pub/why why :pub/activity (str "urn:kimun:activity:" n)}
        [r t] (timed (tx! conn (concat ops [marker
                                            {:head/key "main" :head/batch (str "batch-" n)}
                                            [:db/cas [:head/key "main"] :head/t expect (inc basis)]])))]
    {:t (:t (:db-after r)) :tx (:tx (first (:tx-data r))) :datoms (count (:tx-data r)) :ms t}))

(def rules
  '[[(sub ?x ?y) [?p :prop/a ?x] [?p :prop/r ?r] [?r :rel/name "vocab.rdfs/subClassOf"] [?p :prop/b ?y]]
    [(sub ?x ?y) [?p :prop/a ?x] [?p :prop/r ?r] [?r :rel/name "vocab.rdfs/subClassOf"] [?p :prop/b ?z] (sub ?z ?y)]
    [(up ?c ?d) [?c :context/parent ?d]]
    [(up ?c ?d) [?c :context/parent ?e] (up ?e ?d)]
    [(same ?x ?y) [?r :rel/name "vocab.owl/equivalentClass"] [?p :prop/r ?r] [?p :prop/a ?x] [?p :prop/b ?y]]
    [(same ?x ?y) [?r :rel/name "vocab.owl/equivalentClass"] [?p :prop/r ?r] [?p :prop/a ?y] [?p :prop/b ?x]]
    ;; D4: una proposición se ve en ?c si es de ?c, o si una regla de transporte la trae de otro contexto
    [(visible ?c ?p) [?p :prop/context ?c]]
    [(visible ?c ?p) [?t :transport/to ?c] [?t :transport/from ?c2] [?t :transport/relation ?r]
     [?p :prop/context ?c2] [?p :prop/r ?r]]])

(defn fase-cargar []
  (let [expected (edn/read-string (slurp (str out "/expected.edn")))
        data (edn/read-string (slurp (str out "/data.edn")))
        ps (:propositions data)
        removed (set (:removed-ids data))
        moved (set (:moved-ids data))
        dir (str out "/crab")
        cl (client dir)
        _ (d/create-database cl {:db-name "main"})
        conn (d/connect cl {:db-name "main"})
        [_ t-schema] (timed (tx! conn crab-schema))
        tuple (err-of #(tx! conn tuple-schema))
        _ (say "esquema ms" t-schema "· atributo tupla :rab/rab [:rab/r :rab/a :rab/b] único:" (pr-str tuple))
        _ (tx! conn [{:head/key "main"}])
        b1 (build data ps 1)
        _ (say "entidades:" (pr-str (:counts b1)) "· strings de más de 4096 caracteres:" (:long-strings b1))
        ;; ---- publicación 1: no cabe en una transacción; se carga por fases y la última mueve la cabeza
        [n1 t-load] (timed (load-phases! conn (:phases b1)))
        p1 (publish! conn 1 [] {:expect nil :by "extraer.clj" :why "primera carga"})
        db1 (d/db conn)
        stats (d/db-stats db1)]
    (say "pub 1: carga" t-load "ms," n1 "datoms en" (count (mapcat #(partition-all 4000 %) (:phases b1)))
         "transacciones; transacción final" (pr-str p1))
    (say "datoms" (:datoms stats) "· du" (du dir) "· heap usado MB" (heap-mb))
    (say "datoms por atributo:" (pr-str (into (sorted-map) (:attrs stats))))

    (say "\n== A1. d-q contra la base en disco, refs nativas (forma plana) ==")
    (run-queries db1 expected :nativa)
    (say "== A1/D3. lo mismo con RAB separado (prop -> rab -> r, a, b) ==")
    (run-queries db1 expected :rab)

    (say "\n== A1. pull con navegación inversa ==")
    (let [e [:entity/id "term:kimun.project-session.core"]
          pat '[:entity/id :entity/kind {:prop/_a [:prop/id {:prop/r [:rel/name]} {:prop/b [:entity/id]} {:prop/context [:context/name]}]}
                {:prop/_b [:prop/id {:prop/r [:rel/name]} {:prop/a [:entity/id]}]}]
          r (d/pull db1 pat e)
          n (ffirst (q '[:find (count ?p) :in $ ?e :where [?p :prop/a ?e]] db1 e))
          m (ffirst (q '[:find (count ?p) :in $ ?e :where [?p :prop/b ?e]] db1 e))]
      (say "  pull de" (second e) "· :prop/_a" (count (:prop/_a r)) "(consulta:" n ") · :prop/_b" (count (:prop/_b r))
           "(consulta:" m ") · ms" (pr-str (times 3 #(d/pull db1 pat e))))
      (say "  muestra:" (pr-str (first (:prop/_a r))))
      (let [pid (:prop/id (first (:prop/_a r)))
            pat2 '[:prop/id :proposition/how :proposition/by {:prop/r [:rel/name :rel/doc]} {:prop/a [:entity/id]} {:prop/b [:entity/id]}
                   {:prop/context [:context/name :context/iri]} {:prop/source [:source/path]}
                   {:anchoring/_prop [:anchoring/file :anchoring/line {:anchoring/occurrence [:occurrence/id {:occurrence/revision [:revision/id :revision/root]}]}]}]]
        (say "  pull de una proposición con su relación, contexto, fuente y ocurrencia: ms" (pr-str (times 3 #(d/pull db1 pat2 [:prop/id pid]))))
        (say "  " (pr-str (d/pull db1 pat2 [:prop/id pid]))))
      (let [all (map first (q '[:find ?id :where [_ :prop/id ?id]] db1))
            [n t] (timed (count (mapv #(d/pull db1 '[:prop/id {:prop/r [:rel/name]} {:prop/a [:entity/id]} {:prop/b [:entity/id]} {:prop/context [:context/name]}] [:prop/id %]) all)))]
        (say "  pull de las" n "proposiciones, una por una: ms" t)))

    (say "\n== D1. predicar sobre la relación y el contexto ==")
    (let [qa '[:find (count ?re) :where [?re :rel/name] [?p :prop/a ?re]]
          qused '[:find (count-distinct ?re) :where [?p :prop/r ?re] [?q :prop/a ?re]]
          qc '[:find (count-distinct ?c) :where [?c :context/name] [?p :prop/a ?c]]
          qdom '[:find ?r ?d :where [?dom :rel/name "vocab.rdfs/domain"] [?q :prop/r ?dom] [?q :prop/a ?re] [?q :prop/b ?de]
                 [?re :rel/name ?r] [?de :entity/id ?d] [?p :prop/r ?re]]]
      (say "  relaciones declaradas:" (ffirst (q '[:find (count ?r) :where [?r :rel/name]] db1))
           "· usadas como r:" (ffirst (q '[:find (count-distinct ?r) :where [_ :prop/r ?r]] db1))
           "· relaciones usadas como r que además son A de alguna proposición:" (ffirst (q qused db1))
           "· contextos que son A de alguna proposición:" (or (ffirst (q qc db1)) 0))
      (say "  dominio (rdfs:domain) de las relaciones en uso, un join nativo:" (count (rows (q qdom db1))) "filas, ms" (pr-str (times 3 #(q qdom db1)))))

    (say "\n== D2. la firma como dato: proposiciones cuyo A no tiene el tipo del rdfs:domain de su relación ==")
    (let [direct '[:find (count ?p) :where
                   [?dom :rel/name "vocab.rdfs/domain"] [?ty :rel/name "vocab.rdf/type"]
                   [?q :prop/r ?dom] [?q :prop/a ?re] [?q :prop/b ?d]
                   [?p :prop/r ?re] [?p :prop/a ?a]
                   (not-join [?a ?d ?ty] [?t :prop/a ?a] [?t :prop/r ?ty] [?t :prop/b ?d])]
          closed '[:find (count ?p) :in $ % :where
                   [?dom :rel/name "vocab.rdfs/domain"] [?ty :rel/name "vocab.rdf/type"]
                   [?q :prop/r ?dom] [?q :prop/a ?re] [?q :prop/b ?d]
                   [?p :prop/r ?re] [?p :prop/a ?a]
                   (not-join [?a ?d ?ty] [?t :prop/a ?a] [?t :prop/r ?ty] [?t :prop/b ?d])
                   (not-join [?a ?d ?ty] [?t :prop/a ?a] [?t :prop/r ?ty] [?t :prop/b ?c] (sub ?c ?d))]
          covered '[:find (count ?p) :where [?dom :rel/name "vocab.rdfs/domain"] [?q :prop/r ?dom] [?q :prop/a ?re] [?p :prop/r ?re]]]
      (say "  proposiciones cuya relación tiene rdfs:domain:" (ffirst (q covered db1)))
      ;; con el not-join escrito [?t :prop/r ?ty] primero esta consulta agotó -Xmx2g (salida/cargar-d2-oom.txt):
      ;; Datomic no reordena cláusulas
      (say "  sin tipo directo:" (ffirst (q direct db1)) "ms" (pr-str (times 3 #(q direct db1))))
      (say "  sin tipo directo ni por subClassOf* (regla recursiva):" (pr-str (try (ffirst (q closed db1 rules)) (catch Throwable e (ex-message e))))
           "ms" (pr-str (times 2 #(try (q closed db1 rules) (catch Throwable _ nil))))))

    (say "\n== D4. jerarquía de contextos y transporte como datos (la jerarquía es sintética: prefijo del nombre) ==")
    (let [_ (tx! conn [{:transport/id "vocab->vocab.sh/subClassOf" :transport/from [:context/name "vocab.rdfs"]
                        :transport/to [:context/name "vocab.sh"] :transport/relation [:rel/name "vocab.rdfs/subClassOf"]}])
          dbt (d/db conn)
          own '[:find (count ?p) :in $ ?c :where [?ce :context/name ?c] [?p :prop/context ?ce]]
          vis '[:find (count ?p) :in $ % ?c :where [?ce :context/name ?c] (visible ?ce ?p)]
          anc '[:find ?n :in $ % ?c :where [?ce :context/name ?c] (up ?ce ?d) [?d :context/name ?n]]]
      (say "  ancestros de vocab.sh:" (pr-str (rows (q anc dbt rules "vocab.sh"))))
      (say "  proposiciones de vocab.sh:" (ffirst (q own dbt "vocab.sh"))
           "· visibles en vocab.sh con la regla (subClassOf de vocab.rdfs):" (ffirst (q vis dbt rules "vocab.sh"))
           "ms" (pr-str (times 3 #(q vis dbt rules "vocab.sh"))))
      (say "  sin regla de transporte, visibles en vocab.owl:" (ffirst (q vis dbt rules "vocab.owl"))
           "= propias:" (ffirst (q own dbt "vocab.owl"))))

    (say "\n== D5. alineaciones en el motor (owl:equivalentClass reales) ==")
    (let [pairs '[:find ?x ?y :in $ % :where (same ?a ?b) [?a :entity/id ?x] [?b :entity/id ?y]]
          about '[:find (count ?p) :in $ % :where (same ?a ?b) [?p :prop/a ?b]]]
      (say "  pares (simétricos):" (count (rows (q pairs db1 rules))) "ms" (pr-str (times 3 #(q pairs db1 rules))))
      (say "  proposiciones sobre el término alineado:" (pr-str (ffirst (q about db1 rules)))))

    ;; ---- publicaciones 2 y 3
    (say "\n== A3, A4, B1. publicar en una transacción con la cabeza esperada ==")
    (let [db-before (d/db conn)
          t-before (:t db-before)
          head (fn [] (ffirst (q '[:find ?t :where [?h :head/key "main"] [?h :head/t ?t]] (d/db conn))))
          h1 (head)
          ops2 (concat (for [id removed] [:db/retractEntity [:prop/id id]])
                       (for [id removed] [:db/retractEntity [:anchoring/id (str id "#0")]]))
          ;; C1: antes de publicar, el valor hipotético
          wdb (d/with-db conn)
          [w t-with] (timed (d/with wdb {:tx-data (vec ops2)}))
          spec (:db-after w)
          count-props '[:find (count ?p) :where [?p :prop/id]]
          dangling '[:find (count ?a) :where [?a :anchoring/id] (not [?a :anchoring/prop])]
          orphan-ref '[:find (count ?p) :where [?p :prop/rab] (not [?p :prop/a])]
          [v t-val] (timed [(ffirst (q count-props spec)) (ffirst (q dangling spec)) (ffirst (q orphan-ref spec))])]
      (say "C1. d/with de la publicación 2 (" (count ops2) "ops):" t-with "ms ·" (count (:tx-data w)) "datoms ·"
           "validar sobre el valor hipotético (3 consultas):" t-val "ms →" (pr-str {:props (first v) :anchorings-sin-prop (second v) :props-sin-a (nth v 2)}))
      (say "    la base real no se movió: t" (:t (d/db conn)) "= t antes" t-before
           "· proposiciones reales" (ffirst (q count-props (d/db conn))))
      ;; validar solo lo que el cambio toca: un alta inválida y la consulta acotada a la transacción hipotética
      (let [bad [{:prop/id "prueba-sin-firma" :prop/r [:rel/name "vocab.rdfs/domain"]
                  :prop/a [:entity/id "term:kimun.project-session.core"] :prop/b [:entity/id "term:kimun.project-session.core"]
                  :prop/context [:context/name "desk"] :proposition/how :declared}]
            [w2 t2] (timed (d/with (d/with-db conn) {:tx-data bad}))
            chk '[:find ?id :in $ ?tx :where [?p :prop/id ?id ?tx] [?p :prop/b ?b]
                  [?rg :rel/name "vocab.rdfs/range"] [?p :prop/r ?re] (not-join [?re ?rg] [?s :prop/r ?rg] [?s :prop/a ?re])]
            tx-eid (:tx (first (:tx-data w2)))
            [bad-rows t3] (timed (try (rows (q chk (:db-after w2) tx-eid)) (catch Throwable e (ex-message e))))]
        (say "    d/with de un alta y una consulta acotada a la transacción hipotética (tx" tx-eid "):" t2 "+" t3 "ms →" (pr-str bad-rows)))
      ;; with encadenado: dos pasos de un hook sobre el mismo valor
      (let [[w3 t3] (timed (d/with spec {:tx-data [{:head/key "main" :head/batch "hipotético"}]}))]
        (say "    d/with sobre el resultado de otro d/with:" t3 "ms, t" (:t (:db-after w3))))
      (let [p2 (publish! conn 2 ops2 {:expect h1 :by "agente-x" :why "se quitó resources/kimun/vocab/sh.clj"})
            db2 (d/db conn)
            h2 (head)]
        (say "pub 2 (quita" (count removed) "proposiciones y sus anchorings):" (pr-str p2))
        (say "A4. tras pub 2: entidades con :prop/id =" (ffirst (q count-props db2))
             "· con :entity/id de proposición y sin :prop/r ="
             (or (ffirst (q '[:find (count ?e) :where [?e :entity/kind :proposition] (not [?e :prop/r])] db2)) 0)
             "· anchorings sin proposición =" (or (ffirst (q dangling db2)) 0))
        (say "    nodos que ya nadie nombra (ni como a ni como b):"
             (or (ffirst (q '[:find (count ?e) :where [?e :entity/id] (not [?e :prop/id]) (not [_ :prop/a ?e]) (not [_ :prop/b ?e]) (not [?e :rel/name]) (not [?e :context/name])] db2)) 0)
             "· antes de pub 2:"
             (or (ffirst (q '[:find (count ?e) :where [?e :entity/id] (not [?e :prop/id]) (not [_ :prop/a ?e]) (not [_ :prop/b ?e]) (not [?e :rel/name]) (not [?e :context/name])] db1)) 0)
             "· RAB sin CRAB:" (or (ffirst (q '[:find (count ?t) :where [?t :rab/id] (not [_ :prop/rab ?t])] db2)) 0))
        ;; A3: la cabeza vieja
        (let [stale (err-of #(publish! conn 99 [{:prop/id "no-debe-quedar" :proposition/how :declared}] {:expect h1 :by "otro" :why "carrera"}))]
          (say "A3. publicar con la cabeza vieja (" h1 ", la real es" h2 "):" (pr-str stale))
          (say "    quedó algo de esa transacción:" (pr-str (q '[:find ?p :where [?p :prop/id "no-debe-quedar"]] (d/db conn)))
               "· t" (:t (d/db conn)) "= t de pub 2" (:t p2)))
        ;; idempotencia: el mismo lote otra vez
        (say "A3. reenviar el lote batch-2 (:pub/batch único):"
             (pr-str (err-of #(tx! conn [{:db/id "datomic.tx" :pub/batch "batch-2"}]))))
        ;; función de transacción en el classpath
        (say "A3. función de transacción (kimun-crab.txfn/expect-head, classpath + ion-config.edn), cabeza vieja:"
             (pr-str (err-of #(tx! conn [(list 'kimun-crab.txfn/expect-head "main" h1 12345)]))))
        (say "    misma función, cabeza correcta, sobre d/with:"
             (pr-str (err-of #(d/with (d/with-db conn) {:tx-data [(list 'kimun-crab.txfn/expect-head "main" h2 12345)]}))))
        ;; publicación 3
        (let [b3 (build data (filter #(removed (:id %)) ps) 3)
              mv (for [p ps :when (moved (:id p))]
                   {:anchoring/id (str (:id p) "#0") :anchoring/line (long (inc (get-in p [:at :line])))})
              ops3 (concat (filter :prop/r (nth (:phases b3) 3)) (nth (:phases b3) 4) mv)
              ;; stubs y ocurrencias primero: una ref a una entidad creada en la misma tx necesita tempid
              pre (concat (filter :prop/id (nth (:phases b3) 0)) (nth (:phases b3) 1))
              _ (tx! conn (filter #(or (:prop/id %) (:revision/id %)) pre))
              _ (tx! conn (nth (:phases b3) 2))
              p3 (publish! conn 3 ops3 {:expect h2 :by "agente-y" :why "volvió sh.clj; 50 líneas movidas"})
              db3 (d/db conn)
              hist (d/history db3)
              [t1 t2 t3] [(:t p1) (:t p2) (:t p3)]]
          (say "pub 3 (vuelven" (count removed) "y se mueven" (count moved) "líneas; 2 transacciones previas de entidades + 1):" (pr-str p3))

          (say "\n== B1. lo que dice la transacción ==")
          (say " " (pr-str (sort-by :pub/batch (map first (q '[:find (pull ?tx [:pub/batch :pub/head :pub/by :pub/why :pub/activity :db/txInstant]) :where [?tx :pub/batch]] db3)))))
          (say "  publicaciones de agente-x: ms"
               (pr-str (times 3 #(q '[:find ?b ?why :where [?tx :pub/by "agente-x"] [?tx :pub/batch ?b] [?tx :pub/why ?why]] db3))))

          (say "\n== B2. qué cambió entre dos publicaciones ==")
          (let [by-batch '[:find ?id ?added :in $ ?b :where [?tx :pub/batch ?b] [?p :prop/id ?id ?tx ?added]]
                anch '[:find ?aid ?line ?added :in $ ?b :where [?tx :pub/batch ?b] [?a :anchoring/line ?line ?tx ?added] [?a :anchoring/id ?aid]]
                [r2 m2] (timed (rows (q by-batch hist "batch-2")))
                [r3 m3] (timed (rows (q by-batch hist "batch-3")))
                [a3 ma3] (timed (rows (q anch hist "batch-3")))
                ids (fn [db] (set (map first (q '[:find ?id :where [_ :prop/id ?id]] db))))
                [sd msd] (timed (let [a (ids (d/as-of db3 t1)) b (ids (d/as-of db3 t2))]
                                  [(count (remove b a)) (count (remove a b))]))
                range-q '[:find ?id ?added :in $ ?lo ?hi :where [?p :prop/id ?id ?tx ?added]
                          [(< ?lo ?tx)] [(<= ?tx ?hi)]]
                [rr mrr] (timed (try (rows (q range-q hist (:tx p2) (:tx p3))) (catch Throwable e (ex-message e))))
                [txr mtxr] (timed (try (vec (d/tx-range conn {:start (inc t1) :end (inc t2) :limit -1})) (catch Throwable e (ex-message e))))
                since (d/since db3 t1)
                [s2 ms2] (timed (try (count (q '[:find ?id :where [_ :prop/id ?id]] since)) (catch Throwable e (ex-message e))))
                since2 (d/since db3 t2)
                [s3 ms3] (timed (try (count (q '[:find ?id :where [_ :prop/id ?id]] since2)) (catch Throwable e (ex-message e))))]
            (say "  history por lote, pub 2:" (pr-str (frequencies (map second r2))) "ms" m2
                 "· iguales a las quitadas:" (= (set (map first r2)) removed))
            (say "  history por lote, pub 3:" (pr-str (frequencies (map second r3))) "ms" m3
                 "(solo la transacción final: las entidades de la vuelta fueron en transacciones previas sin lote)")
            (say "  history por rango de t (pub 2, pub 3]:" (if (string? rr) rr (pr-str (frequencies (map second rr)))) "ms" mrr)
            (say "  anchorings de pub 3, líneas:" (pr-str (frequencies (map #(nth % 2) a3))) "ms" ma3 "· muestra" (pr-str (take 2 (sort a3))))
            (say "  diferencia de conjuntos entre as-of pub 1 y as-of pub 2 [bajas altas]:" (pr-str sd) "ms" msd)
            (say "  tx-range (pub 1, pub 2]:" (if (string? txr) txr (str (count txr) " transacciones, " (reduce + (map (comp count :data) txr)) " datoms")) "ms" mtxr)
            (say "  since pub 1 (pub 2 solo quitó):" s2 "ms" ms2 "· since pub 2:" s3 "ms" ms3)
            (say "  causa de cada baja, en la misma consulta: ms"
                 (pr-str (times 3 #(q '[:find ?id ?why ?by :in $ ?b :where [?tx :pub/batch ?b] [?p :prop/id ?id ?tx false] [?tx :pub/why ?why] [?tx :pub/by ?by]] hist "batch-2")))))

          (say "\n== B3. como estaba en la publicación t ==")
          (let [cq '[:find ?r (count ?p) :where [?p :prop/r ?re] [?re :rel/name ?r]]
                n (fn [db] (reduce + (map second (q cq db))))]
            (say "  count-by-rel ahora:" (n db3) "ms" (pr-str (times 3 #(q cq db3))))
            (say "  as-of pub 2:" (n (d/as-of db3 t2)) "ms" (pr-str (times 3 #(q cq (d/as-of db3 t2)))))
            (say "  as-of pub 1:" (n (d/as-of db3 t1)) "ms" (pr-str (times 3 #(q cq (d/as-of db3 t1)))))
            (say "  A3. lector por la cabeza: as-of (:head/t) =" (head) "→" (n (d/as-of db3 (head)))))
          (let [stats (d/db-stats db3)]
            (say "\ntras 3 publicaciones: datoms" (:datoms stats) "· du" (du dir) "· heap usado MB" (heap-mb))
            (spit (str out "/ts.edn") (pr-str {:t1 t1 :t2 t2 :t3 t3}))))))))

;; ---------------------------------------------------------------------------
(defn fase-reabrir []
  (let [{:keys [t1 t2]} (edn/read-string (slurp (str out "/ts.edn")))
        [conn tc] (timed (d/connect (client (str out "/crab")) {:db-name "main"}))
        db (d/db conn)
        cq '[:find ?r (count ?p) :where [?p :prop/r ?re] [?re :rel/name ?r]]
        [n tq] (timed (reduce + (map second (q cq db))))
        [n2 tq2] (timed (reduce + (map second (q cq db))))
        [a ta] (timed (reduce + (map second (q cq (d/as-of db t2)))))
        [h th] (timed (count (q '[:find ?id ?added :in $ ?b :where [?tx :pub/batch ?b] [?p :prop/id ?id ?tx ?added]] (d/history db) "batch-2")))]
    (say "connect" tc "ms · primera consulta" tq "ms (" n ") · segunda" tq2 "ms · as-of pub 2" ta "ms (" a ") · history pub 2" th "ms (" h "filas)")
    (say "heap usado MB" (heap-mb) "· du" (du (str out "/crab")))
    ;; soltar la base como hace kimun.database/close!: la corrida siguiente mide el connect tras un cierre limpio
    (say "release-db:" (pr-str (err-of #((requiring-resolve 'datomic.local/release-db)
                                          {:system "kimun" :db-name "main" :storage-dir (str out "/crab")}))))))

(defn fase-bordes2
  "noHistory después de cerrar y volver a abrir las bases de `bordes`."
  []
  (doseq [n ["con-historia" "sin-historia"]]
    (let [dir (str out "/bordes")
          [c t] (timed (d/connect (client dir) {:db-name n}))
          db (d/db c)]
      (say n ": connect" t "ms · datoms de :calc/value en history"
           (count (q '[:find ?e ?v ?tx ?op :where [?e :calc/value ?v ?tx ?op]] (d/history db)))
           "· vigentes" (count (q '[:find ?e ?v :where [?e :calc/value ?v]] db))
           "· du" (du (str dir "/kimun/" n)))
      (say "  release-db:" (pr-str (err-of #((requiring-resolve 'datomic.local/release-db)
                                              {:system "kimun" :db-name n :storage-dir dir}))))
      (say "  du tras soltar" (du (str dir "/kimun/" n))))))

;; ---------------------------------------------------------------------------
(defn fase-bordes []
  (let [dir (str out "/bordes")
        cl (client dir)
        mk (fn [n s] (d/create-database cl {:db-name n}) (let [c (d/connect cl {:db-name n})] (tx! c s) c))]
    ;; límite por transacción
    (let [c (mk "limite" (schema [[:x/id :string :identity] [:x/a :string] [:x/b :string] [:x/c :string]]))
          big (fn [n] (for [i (range n)] {:x/id (str "id-" n "-" i) :x/a "a" :x/b "b" :x/c "c"}))]
      (doseq [n [20000 30000 60000]]
        (let [[r t] (timed (err-of #(tx! c (big n))))]
          (say "una transacción de" n "entidades (" (* 4 n) "datoms):" (pr-str r) "ms" t)))
      (say "string de 4096:" (pr-str (err-of #(tx! c [{:x/id "s1" :x/a (apply str (repeat 4096 "x"))}])))
           "· de 4097:" (pr-str (err-of #(tx! c [{:x/id "s2" :x/a (apply str (repeat 4097 "x"))}])))))
    ;; tupla compuesta única sobre refs (identidad del RAB) y upsert
    (let [c (mk "tupla" (concat (schema [[:n/id :string :identity] [:rab/r :ref] [:rab/a :ref] [:rab/b :ref] [:rab/note :string]])))]
      (say "esquema de tupla:" (pr-str (err-of #(tx! c [{:db/ident :rab/rab :db/valueType :db.type/tuple :db/tupleAttrs [:rab/r :rab/a :rab/b]
                                                           :db/cardinality :db.cardinality/one :db/unique :db.unique/identity}]))))
      (tx! c [{:n/id "r"} {:n/id "a"} {:n/id "b"}])
      (say "primer RAB:" (pr-str (err-of #(tx! c [{:rab/r [:n/id "r"] :rab/a [:n/id "a"] :rab/b [:n/id "b"] :rab/note "uno"}]))))
      (say "el mismo RAB otra vez, sin id propio:" (pr-str (err-of #(tx! c [{:rab/r [:n/id "r"] :rab/a [:n/id "a"] :rab/b [:n/id "b"] :rab/note "dos"}]))))
      (say "entidades RAB:" (ffirst (q '[:find (count ?e) :where [?e :rab/r]] (d/db c)))
           "· tupla guardada:" (pr-str (q '[:find ?t :where [_ :rab/rab ?t]] (d/db c)))))
    ;; :db/ensure con predicado de entidad
    (let [c (mk "ensure" (schema [[:n/id :string :identity] [:rab/r :ref] [:rab/a :ref] [:rab/b :ref]]))]
      (say "esquema :db.entity/preds:" (pr-str (err-of #(tx! c [{:db/ident :rab/guard :db.entity/attrs [:rab/r :rab/a :rab/b]
                                                                   :db.entity/preds 'kimun-crab.txfn/rab-complete?}]))))
      (tx! c [{:n/id "r"} {:n/id "a"}])
      (say ":db/ensure con RAB incompleto:" (pr-str (err-of #(tx! c [{:rab/r [:n/id "r"] :rab/a [:n/id "a"] :db/ensure :rab/guard}])))))
    ;; noHistory: 2000 claves, 30 reescrituras de un valor de 200 caracteres
    (doseq [[n flags] [["con-historia" []] ["sin-historia" [:no-history]]]]
      (let [c (mk n (schema [[:calc/key :string :identity] (into [:calc/value :string] flags)]))
            v (fn [i r] (apply str (take 200 (cycle (str "valor-" i "-" r "-")))))
            [_ t] (timed (dotimes [r 30] (tx! c (for [i (range 2000)] {:calc/key (str "k" i) :calc/value (v i r)}))))
            db (d/db c)
            h (count (q '[:find ?e ?v ?tx ?op :where [?e :calc/value ?v ?tx ?op]] (d/history db)))]
        (say n ": 30 reescrituras de 2000 valores en" t "ms · datoms vigentes" (:datoms (d/db-stats db))
             "· datoms de :calc/value en history" h)))
    (let [sizes (for [n ["limite" "tupla" "ensure" "con-historia" "sin-historia"]] [n (du (str dir "/kimun/" n))])]
      (say "du por base:" (pr-str sizes)))))

(case phase
  "hoy" (fase-hoy)
  "cargar" (fase-cargar)
  "reabrir" (fase-reabrir)
  "bordes" (fase-bordes)
  "bordes2" (fase-bordes2))
(shutdown-agents)
(System/exit 0)
