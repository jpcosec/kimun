;; Las medidas de docs/v2/drafts/diseno-database-datomic.md, sobre MilaDB.
;;   clojure -J-Xmx2g -Sdeps '{:paths [] :deps {miladb/miladb {:local/root "<clon>"}}}' \
;;     -M proof.clj load|reopen|hold|intrude STORE.mdb [OUT]
;; OUT trae data.edn y expected.edn (extract.clj); queries.edn está junto a este archivo.
(require '[clojure.edn :as edn] '[clojure.java.io :as io])
(def t-req (System/nanoTime))
(require '[miladb.api :as m])
(defn ms-since [t] (/ (Math/round (/ (- (System/nanoTime) t) 1e5)) 10.0))
(println "require miladb.api" (ms-since t-req) "ms")

(def mode (first *command-line-args*))
(def store (second *command-line-args*))
(def out (nth *command-line-args* 2 nil))
(def queries (edn/read-string (slurp (io/file (.getParent (io/file *file*)) "queries.edn"))))

(defmacro timed
  "[valor-o-{:error} ms]; un error o más de `secs` segundos no corta la corrida."
  [secs & body]
  `(let [t# (System/nanoTime)
         f# (future (try (do ~@body)
                         (catch Throwable e# {:error (str (.getName (class e#)) ": " (ex-message e#))})))
         r# (deref f# (* 1000 ~secs) {:error (str "sin respuesta en " ~secs " s")})]
     (when-not (realized? f#) (future-cancel f#))
     [r# (ms-since t#)]))
(defn say [label [r t]] (println label "->" (pr-str r) (str "(" t " ms)")) r)
(defn rows [r] (if (map? r) r (set (map #(if (sequential? %) (vec %) [%]) r))))
(defn run-q [db k] (let [{:keys [kimun inputs]} (queries k)] (apply m/q kimun db inputs)))
(defn n-props [db] (m/q '[:find (count ?p) . :where [?p :prop/seq]] db))

(defn five [db expected]
  (println "consulta: MilaDB 1ª / 2ª ms · filas MilaDB · filas graph-query · iguales")
  (doseq [k [:count-by-rel :join-anchor :two-hop :declared :not-clause]]
    (let [[r a] (timed 120 (rows (run-q db k)))
          [_ b] (timed 120 (rows (run-q db k)))
          exp (:rows (expected k))]
      (println (name k) a "/" b "ms ·" (if (map? r) r (count r)) "·" (count exp) "·" (= r exp)))))

(case mode
  "load"
  (let [{:keys [schema tx anchorings]} (edn/read-string (slurp (str out "/data.edn")))
        expected (edn/read-string (slurp (str out "/expected.edn")))
        attrs (vec (concat
                    (for [[k v] schema] (merge {:db/ident k :db/cardinality :db.cardinality/one} v))
                    (for [[k t & u] [[:anchoring/id :string :u] [:anchoring/prop :ref] [:anchoring/file :string]
                                     [:anchoring/line :long] [:anchoring/how :keyword] [:anchoring/by :string]
                                     [:anchoring/reason :string] [:anchoring/replaces :string]
                                     [:pub/head :string] [:big/text :string]]]
                      (cond-> {:db/ident k :db/valueType (keyword "db.type" (name t))
                               :db/cardinality :db.cardinality/one}
                        u (assoc :db/unique :db.unique/identity)))))
        chunks #(partition-all 4000 %)
        _ (say "create-database" (timed 60 (m/create-database store)))
        [c tc] (timed 60 (m/connect store))
        _ (println "connect" tc "ms")
        _ (say "schema" (timed 60 (do (m/transact c attrs) (count attrs))))
        ids (distinct (keep :entity/id tx))
        _ (say "stubs" (timed 300 (do (doseq [ch (chunks (map #(hash-map :entity/id %) ids))] (m/transact c (vec ch)))
                                      (count ids))))
        _ (say "entities+props tal como salen de db->tx-data (mapas con :entity/id ya existente)"
               (timed 600 (do (m/transact c [(first (filter :entity/id tx))]) :aceptado)))
        ;; MilaDB no hace upsert por identidad: el mapa nombra su entidad con :db/id
        named (map #(if-let [id (:entity/id %)] (-> % (dissoc :entity/id) (assoc :db/id [:entity/id id])) %) tx)
        _ (say "entities+props con :db/id [:entity/id …]" (timed 600 (do (doseq [ch (chunks named)] (m/transact c (vec ch))) (count tx))))
        _ (say "anchorings" (timed 300 (do (doseq [ch (chunks anchorings)] (m/transact c (vec ch))) (count anchorings))))
        db (m/db c)
        _ (say "datoms (con historia)" (timed 120 (:datoms (m/db-stats db))))
        _ (say "datoms vigentes (:eavt)" (timed 120 (count (m/datoms db :eavt))))
        _ (println "archivo MB tras la carga" (/ (.length (io/file store)) 1048576.0))
        _ (five db expected)
        nots (fn [clause] (rows (m/q (conj '[:find ?id :where [?e :entity/kind :anchor] [?e :entity/id ?id]] clause) db)))
        _ (say "not-clause con (not-join [?e] [?p :prop/a ?e]), iguales"
               (timed 120 (let [r (nots '(not-join [?e] [?p :prop/a ?e]))] (if (map? r) r (= r (:rows (expected :not-clause)))))))
        _ (say "not-clause con (not [_ :prop/a ?e]), iguales"
               (timed 120 (let [r (nots '(not [_ :prop/a ?e]))] (if (map? r) r (= r (:rows (expected :not-clause)))))))
        _ (say "count-by-rel agrupando fuera de la consulta, iguales"
               (timed 120 (= (:rows (expected :count-by-rel))
                             (set (map (fn [[r ps]] [r (count ps)])
                                       (group-by first (m/q '[:find ?r ?p :where [?p :prop/r ?r]] db)))))))
        rec (say "regla recursiva" (timed 120 (let [r (rows (run-q db :recursive))] (if (map? r) r (count r)))))
        _ (println "regla recursiva: filas graph-query" (count (:rows (expected :recursive)))
                   "iguales" (= (:rows (expected :recursive)) (first (timed 120 (rows (run-q db :recursive))))))
        pid (ffirst (:rows (expected :declared)))
        _ (say "pull" (timed 30 (m/pull db '[:prop/id :prop/r {:prop/a [:entity/id :entity/kind]} {:prop/b [:entity/id]}]
                                        [:prop/id pid])))
        ;; el archivo con cantidad de proposiciones observadas más parecida a la prueba de Datomic (259)
        by-file (frequencies (keep :prop/source-file (filter #(= :observed (:proposition/how %)) tx)))
        [file n] (apply min-key #(Math/abs (- 259 (long (val %)))) by-file)
        pids (m/q '[:find [?id ...] :in $ ?f :where [?p :prop/source-file ?f] [?p :proposition/how :observed] [?p :prop/id ?id]] db file)
        aids (m/q '[:find [?id ...] :in $ ?f :where [?p :prop/source-file ?f] [?p :proposition/how :observed]
                    [?a :anchoring/prop ?p] [?a :anchoring/id ?id]] db file)
        ops (vec (concat (for [i aids] [:db/retractEntity [:anchoring/id i]])
                         (for [i pids] [:db/retractEntity [:prop/id i]])))
        t0 (m/basis-t db)
        before (n-props db)
        _ (println "archivo a retractar" file "props" (count pids) "anchorings" (count aids) "t0" t0 "props antes" before)
        _ (say "with de lo mismo: [props especulativo, props real]"
               (timed 120 (let [w (m/with db ops)] [(n-props (:db-after w)) (n-props (m/db c))])))
        _ (say "retract file, una tx: props después" (timed 120 (do (m/transact c ops) (n-props (m/db c)))))
        now (m/db c)
        _ (say "valor anterior de la base, intacto" (timed 60 (n-props db)))
        _ (say "as-of t0: props" (timed 60 (n-props (m/as-of now t0))))
        _ (say "count-by-rel agrupado fuera, as-of t0: relaciones" (timed 60 (count (group-by first (m/q '[:find ?r ?p :where [?p :prop/r ?r]] (m/as-of now t0))))))
        _ (say "history: retracciones de :prop/id" (timed 60 (count (m/q '[:find ?p ?v :where [?p :prop/id ?v ?tx false]] (m/history now)))))
        _ (say "history: valores de :prop/id" (timed 60 (count (m/q '[:find ?p ?v :where [?p :prop/id ?v]] (m/history now)))))
        _ (say ":db/cas con valor viejo" (timed 30 (do (m/transact c [{:entity/id "cas" :pub/head "a"}])
                                                      (m/transact c [[:db/cas [:entity/id "cas"] :pub/head "otro" "b"]])
                                                      :aceptado)))
        _ (say "string de 100000 caracteres" (timed 30 (do (m/transact c [{:entity/id "big" :big/text (apply str (repeat 100000 "x"))}]) :aceptado)))
        _ (say "string de 16384 bytes" (timed 30 (do (m/transact c [{:entity/id "big2" :big/text (apply str (repeat 16384 "x"))}]) :aceptado)))
        _ (say "string de 16385 bytes" (timed 30 (do (m/transact c [{:entity/id "big3" :big/text (apply str (repeat 16385 "x"))}]) :aceptado)))]
    (spit (str store ".t0") (pr-str {:t0 t0 :before before}))
    (say "release" (timed 60 (m/release c)))
    (println "archivo MB al cerrar" (/ (.length (io/file store)) 1048576.0)))

  "reopen"
  (let [{:keys [t0 before]} (edn/read-string (slurp (str store ".t0")))
        [c tc] (timed 60 (m/connect store))
        _ (println "connect" tc "ms")
        db (m/db c)]
    (say "primera consulta (declared): filas" (timed 120 (count (run-q db :declared))))
    (say "as-of tras reabrir: props" (timed 60 (n-props (m/as-of db t0))))
    (println "esperado" before)
    (say "props ahora" (timed 60 (n-props db)))
    (m/release c))

  ;; escribe sin parar y dice cada tx confirmada; se mata con kill -9 desde fuera
  "crash-write"
  (let [_ (m/create-database store)
        c (m/connect store)]
    (m/transact c [{:db/ident :n/id :db/valueType :db.type/long :db/cardinality :db.cardinality/one :db/unique :db.unique/identity}
                   {:db/ident :n/doc :db/valueType :db.type/string :db/cardinality :db.cardinality/one}])
    (doseq [i (range)]
      (m/transact c (vec (for [j (range 200)] {:n/id (+ (* 200 i) j) :n/doc "x"})))
      (println "confirmada" i) (flush)))

  "crash-check"
  (let [[c tc] (timed 60 (m/connect store))
        _ (println "connect tras kill -9" (if (map? c) c :abrio) tc "ms")
        n (m/q '[:find (count ?e) . :where [?e :n/id]] (m/db c))]
    (println "entidades" n "= transacciones completas" (/ n 200.0))
    (say "escribe después" (timed 30 (do (m/transact c [{:n/id -1}]) :ok)))
    (m/release c))

  "hold"
  (let [c (m/connect store)]
    (println "holder: conectado, basis-t" (m/basis-t (m/db c)))
    (Thread/sleep 25000)
    (say "holder: escribe mientras el otro espera" (timed 30 (do (m/transact c [{:entity/id "hold"}]) :ok)))
    (m/release c)
    (println "holder: cerrado"))

  "intrude"
  (let [t (System/nanoTime)
        f (future (try (let [c (m/connect store)] [:abrio (m/basis-t (m/db c))])
                       (catch Throwable e [:error (ex-message e)])))]
    (println "intruder: a los 8 s ->" (deref f 8000 :sigue-esperando))
    (println "intruder: a los 40 s ->" (deref f 32000 :sigue-esperando) (str "(" (ms-since t) " ms)"))))
(shutdown-agents)
(System/exit 0)
