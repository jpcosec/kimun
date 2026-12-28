;; Casos mínimos: cada falla de PRELIMINAR.md y cada cosa que kimun.database.core
;; le pide a Datomic, sobre una base nueva.
;;   clojure -J-Xmx2g -Sdeps '{:paths [] :deps {miladb/miladb {:local/root "<clon>"}}}' -M casos.clj DIR
(require '[miladb.api :as m])
(def dir (first *command-line-args*))
(defmacro tr [label & body]
  `(let [f# (future (try (pr-str (do ~@body))
                         (catch Throwable e# (str "ERROR " (.getName (class e#)) ": " (ex-message e#)))))
         r# (deref f# 60000 "SIN RESPUESTA en 60 s")]
     (println ~label "->" (let [s# (str r#)] (subs s# 0 (min 300 (count s#)))))))
(defn fresh [n schema]
  (let [f (str dir "/" n ".mdb")]
    (m/create-database f)
    (doto (m/connect f) (m/transact schema))))
(defn attr [k t & flags]
  (cond-> {:db/ident k :db/valueType (keyword "db.type" (name t)) :db/cardinality :db.cardinality/one}
    (some #{:u} flags) (assoc :db/unique :db.unique/identity)
    (some #{:many} flags) (assoc :db/cardinality :db.cardinality/many)))

(println "== 1. agregado agrupado")
(def c (fresh "agg" [(attr :p/r :string) (attr :p/n :long)]))
(m/transact c (vec (for [i (range 300)] {:p/r (str "r" (mod i 3)) :p/n i})))
(tr "[:find ?r (count ?p)] con 3 valores de ?r (esperado 3 filas de 100)"
    (m/q '[:find ?r (count ?p) :where [?p :p/r ?r]] (m/db c)))
(tr "[:find (count ?p) .]" (m/q '[:find (count ?p) . :where [?p :p/r]] (m/db c)))
(tr "[:find ?r (sum ?n) :with ?p]" (m/q '[:find ?r (sum ?n) :with ?p :where [?p :p/r ?r] [?p :p/n ?n]] (m/db c)))
(tr "(count-distinct ?r)" (m/q '[:find (count-distinct ?r) :where [?p :p/r ?r]] (m/db c)))
(tr "agrupar fuera: (frequencies (map first rows))" (frequencies (map first (m/q '[:find ?r ?p :where [?p :p/r ?r]] (m/db c)))))

(println "== 2. regla recursiva")
(def rules '[[(reach ?x ?y) [?x :n/next ?y]] [(reach ?x ?y) [?x :n/next ?z] (reach ?z ?y)]])
(defn chain [n cycle?]
  (let [c (fresh (str "chain" n (when cycle? "c")) [(attr :n/id :long :u) (attr :n/next :ref)])]
    (m/transact c (vec (for [i (range n)] {:n/id i})))
    (m/transact c (vec (for [i (range (dec n))] {:db/id [:n/id i] :n/next [:n/id (inc i)]})))
    (when cycle? (m/transact c [{:db/id [:n/id (dec n)] :n/next [:n/id 0]}]))
    c))
(defn reach-count [c] (count (m/q '[:find ?y :in $ % :where [?s :n/id 0] (reach ?s ?y)] (m/db c) rules)))
(doseq [[n cycle?] [[50 true] [200 false] [300 false] [500 false] [1000 false] [3000 true]]]
  (let [c (chain n cycle?)]
    (tr (str "cadena de " n (if cycle? " con ciclo" " sin ciclo") ", alcanzables desde 0") (reach-count c))
    (when (#{500 1000} n)
      (tr "  lo mismo en un hilo con pila de 1 GB"
          (let [p (promise)]
            (doto (Thread. nil #(deliver p (try (reach-count c) (catch Throwable e (str "ERROR " (class e))))) "big" (* 1024 1024 1024)) .start)
            (deref p 50000 "SIN RESPUESTA en 50 s"))))
    (m/release c)))

(println "== 3. identidad, refs y tempids en una transacción")
(def c (fresh "ids" [(attr :e/id :string :u) (attr :e/doc :string) (attr :e/ref :ref) (attr :e/tags :string :many)
                     (attr :pub/head :string)]))
(tr "mapa nuevo con atributo de identidad" (do (m/transact c [{:e/id "a" :e/doc "1"}]) :ok))
(tr "upsert: otro mapa con la misma identidad" (do (m/transact c [{:e/id "a" :e/doc "2"}]) (:e/doc (m/entity (m/db c) [:e/id "a"]))))
(tr "lo mismo con :db/id lookup ref" (do (m/transact c [{:db/id [:e/id "a"] :e/doc "3"}]) (:e/doc (m/entity (m/db c) [:e/id "a"]))))
(tr "lookup ref a una entidad creada en la misma tx" (do (m/transact c [{:e/id "x1"} {:e/id "x2" :e/ref [:e/id "x1"]}]) :ok))
(tr "  tras ese error, ¿quedó algo de la tx? (atomicidad)" (m/q '[:find [?d ...] :where [?e :e/id ?d] [(clojure.string/starts-with? ?d "x")]] (m/db c)))
(m/transact c [{:e/id "b"}])
(m/transact c [{:e/id "c" :e/ref [:e/id "b"]}])
(tr "tempid string compartido en la misma tx"
    (do (m/transact c [{:db/id "t1" :e/id "d"} {:e/id "e" :e/ref "t1"}])
        (m/q '[:find ?x . :where [?e :e/id "e"] [?e :e/ref ?r] [?r :e/id ?x]] (m/db c))))
(tr "[:db/add \"tempid\" attr v]" (do (m/transact c [[:db/add "t2" :e/id "f"]]) :ok))
(tr "atributos en la transacción con {:db/id \"datomic.tx\" :pub/head …}: tempids que devuelve"
    (keys (:tempids (m/transact c [{:db/id "datomic.tx" :pub/head "abc"} {:e/id "g"}]))))
(def r (m/transact c [{:db/id "miladb.tx" :pub/head "def"} {:e/id "g2"}]))
(tr "lo mismo con el tempid propio \"miladb.tx\": :pub/head de la entidad :tx-eid del informe" (:pub/head (m/entity (m/db c) (:tx-eid r))))
(tr "de un datom a su transacción, como en Datomic ([?e a v ?tx] [?tx :pub/head ?h])"
    (m/q '[:find ?h :where [?e :e/id "g2" ?tx] [?tx :pub/head ?h]] (m/db c)))
(tr "de un datom a su transacción por :miladb/tx-id"
    (m/q '[:find ?h :where [?e :e/id "g2" ?t] [?tx :miladb/tx-id ?t] [?tx :pub/head ?h]] (m/db c)))
(tr "última cabeza publicada: (max ?t) y luego su :pub/head"
    (let [db (m/db c) t (m/q '[:find (max ?t) . :where [?tx :pub/head _] [?tx :miladb/tx-id ?t]] db)]
      [t (m/q '[:find ?h . :in $ ?t :where [?tx :miladb/tx-id ?t] [?tx :pub/head ?h]] db t)]))
(tr "informe de transact: llaves" (sort (keys (m/transact c [{:e/id "h"}]))))
(tr ":db/cas" (m/transact c [[:db/cas [:e/id "a"] :e/doc "3" "4"]]))
(tr "[:db/retract e a] sin valor (así retracta kimun.database.core)" (do (m/transact c [[:db/retract [:e/id "a"] :e/doc]]) :ok))
(tr "[:db/retractAttribute e a]" (do (m/transact c [[:db/retractAttribute [:e/id "a"] :e/doc]]) (:e/doc (m/entity (m/db c) [:e/id "a"]))))
(tr "cardinalidad many con vector" (do (m/transact c [{:db/id [:e/id "a"] :e/tags ["x" "y"]}]) (m/q '[:find [?t ...] :where [?e :e/id "a"] [?e :e/tags ?t]] (m/db c))))
(tr "atributo sin esquema en una tx" (do (m/transact c [{:no/existe 1}]) :ok))
(tr "atributo sin esquema en una consulta" (m/q '[:find ?e :where [?e :no/existe]] (m/db c)))
(tr "tupla (:db/tupleAttrs)" (do (m/transact c [{:db/ident :e/par :db/valueType :db.type/tuple :db/tupleAttrs [:e/id :e/doc] :db/cardinality :db.cardinality/one}]) :ok))

(println "== 4. consultas que usa kimun.database.core")
(tr ":find escalar" (m/q '[:find ?d . :where [?e :e/id "a"] [?e :e/id ?d]] (m/db c)))
(tr ":find colección" (sort (m/q '[:find [?d ...] :where [?e :e/id ?d]] (m/db c))))
(tr "(pull ?e [...]) en :find con [?id ...] de entrada"
    (m/q '[:find (pull ?e [:e/id {:e/ref [:e/id]}]) :in $ [?id ...] :where [?e :e/id ?id]] (m/db c) ["c" "e"]))
(tr "pull suelto" (m/pull (m/db c) '[:e/id {:e/ref [:e/id]}] [:e/id "c"]))
(tr "pull de lo que no existe" (m/pull (m/db c) '[:e/id] [:e/id "nadie"]))
(tr "datoms :aevt de un atributo: [e v] del primero" (let [d (first (m/datoms (m/db c) :aevt :e/id))] [(type d) (pr-str d)]))
(tr "clojure.string/starts-with?" (m/q '[:find [?d ...] :where [?e :e/id ?d] [(clojure.string/starts-with? ?d "a")]] (m/db c)))
(tr "llama cualquier var cargada que la consulta nombre (clojure.java.io/file)" (m/q '[:find ?v . :where [(clojure.java.io/file "x") ?f] [(str ?f) ?v]] (m/db c)))
(tr "or / not-join" (count (m/q '[:find ?e :where (or [?e :e/id "a"] [?e :e/id "b"]) (not-join [?e] [?e :e/ref _])] (m/db c))))
(tr "tipo del id de entidad y de basis-t" [(type (:db/id (m/entity (m/db c) [:e/id "a"]))) (type (m/basis-t (m/db c)))])

(println "== 5. with, as-of, history")
(def t0 (m/basis-t (m/db c)))
(def v0 (m/db c))
(tr "with no escribe: [especulativo real]"
    (let [w (m/with (m/db c) [{:e/id "espec"}])]
      [(m/q '[:find ?e . :where [?e :e/id "espec"]] (:db-after w)) (m/q '[:find ?e . :where [?e :e/id "espec"]] (m/db c))]))
(tr "with sobre un with" (let [w (m/with (:db-after (m/with (m/db c) [{:e/id "w1"}])) [{:e/id "w2"}])]
                           (count (m/q '[:find ?d :where [?e :e/id ?d] [(clojure.string/starts-with? ?d "w")]] (:db-after w)))))
(m/transact c [[:db/retractEntity [:e/id "c"]]])
(tr "tras retractEntity: ahora / valor viejo / as-of t0 / history"
    (let [qy '[:find ?e :where [?e :e/id "c"]]]
      [(count (m/q qy (m/db c))) (count (m/q qy v0)) (count (m/q qy (m/as-of (m/db c) t0))) (count (m/q qy (m/history (m/db c))))]))
(tr "history con added? (5ª posición)" (m/q '[:find ?added :where [?e :e/id "c" ?tx ?added]] (m/history (m/db c))))

(println "== 6. tamaños")
(doseq [n [4097 16384 16385 100000]]
  (tr (str "string de " n " caracteres ASCII") (do (m/transact c [{:e/id (str "s" n) :e/doc (apply str (repeat n "x"))}]) :ok)))
(tr "string de 8192 caracteres «ñ» (16384 bytes UTF-8)" (do (m/transact c [{:e/id "ñ1" :e/doc (apply str (repeat 8192 "ñ"))}]) :ok))
(tr "string de 8193 caracteres «ñ»" (do (m/transact c [{:e/id "ñ2" :e/doc (apply str (repeat 8193 "ñ"))}]) :ok))
(tr ":db.type/bytes fuera de línea, 1 MB" (do (m/transact c m/blob-schema)
                                            (m/transact c [{:miladb.blob/key :k/uno :miladb.blob/data (byte-array 1000000)}])
                                            (alength ^bytes (:miladb.blob/data (m/entity (m/db c) [:miladb.blob/key :k/uno])))))

(println "== 7. conexiones e interrupción")
(tr "segundo connect al mismo archivo, mismo proceso (5 s)"
    (deref (future (try (m/connect (str dir "/ids.mdb")) :abrio (catch Throwable e (str "ERROR " (ex-message e))))) 5000 :se-queda-esperando))
(def ci (fresh "interrupt" [(attr :e/id :string :u) (attr :e/doc :string)]))
(def th (Thread. #(try (m/transact ci (vec (for [i (range 10000)] {:e/id (str "i" i) :e/doc "x"}))) (catch Throwable _ nil))))
(.start th) (Thread/sleep 100) (.interrupt th) (.join th 40000)
(tr "Thread.interrupt durante un transact de 10.000 entidades: ¿terminó el hilo?" (not (.isAlive th)))
(tr "  leer después, misma conexión" (count (m/q '[:find ?d :where [?e :e/id ?d]] (m/db ci))))
(tr "  escribir después, misma conexión" (do (m/transact ci [{:e/id "tras-interrupt"}]) :ok))
(tr "  cerrar y reabrir el archivo: entidades" (do (try (m/release ci) (catch Throwable _ nil))
                                                    (let [c2 (m/connect (str dir "/interrupt.mdb"))]
                                                      (m/transact c2 [{:e/id "tras-reabrir"}])
                                                      (count (m/q '[:find ?d :where [?e :e/id ?d]] (m/db c2))))))

(println "== 8. transacciones grandes (dos datoms por entidad), una base nueva cada vez")
(doseq [n [5000 20000 50000]]
  (let [cb (fresh (str "big" n) [(attr :e/id :string :u) (attr :e/doc :string)])
        t (System/nanoTime)]
    (tr (str "una transacción de " n " entidades") (do (m/transact cb (vec (for [i (range n)] {:e/id (str "n" i) :e/doc "x"}))) (str (long (/ (- (System/nanoTime) t) 1e6)) " ms")))))
(shutdown-agents)
(System/exit 0)
