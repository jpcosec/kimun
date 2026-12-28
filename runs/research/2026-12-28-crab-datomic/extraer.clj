;; Paso 1. Corre con el código de kimun, desde una copia temporal del repo:
;;   clojure -J-Xmx2g -M:dev <este archivo> OUT <consultas.edn>
;; Deja en OUT:
;;   data.edn      las proposiciones reales (mapas del núcleo), los mapas de transacción de
;;                 datom-mapping, las relaciones y los contextos declarados
;;   expected.edn  lo que graph-query (vista :mem) contesta a cada consulta `:vista`, con tiempos
;;   actual/       una base Datomic Local escrita por graph-store (el esquema de hoy) con tres
;;                 publicaciones: todo; sin un archivo fuente; con el archivo de vuelta y la línea
;;                 de 50 anchorings movida
(require '[clojure.edn :as edn]
         '[kimun.project-session.interface :as ps]
         '[kimun.session.interface.session :as session]
         '[kimun.datom-mapping.interface.datalog :as datalog]
         '[kimun.graph.interface.db :as gdb]
         '[kimun.graph-store.interface :as gs]
         '[kimun.graph-store.core :as gs-core]
         '[kimun.graph-query.interface :as gq])

(def out (first *command-line-args*))
(def queries (edn/read-string (slurp (second *command-line-args*))))
(defn ms [t] (/ (Math/round (/ (- (System/nanoTime) t) 1e5)) 10.0))
(defn spit-edn [f v]
  (binding [*print-length* nil *print-level* nil *print-namespace-maps* false]
    (spit (str out "/" f) (pr-str v))))

(def t0 (System/nanoTime))
(def info (ps/open-project-session (System/getProperty "user.dir") {:memory true}))
(def open-ms (ms t0))
(def db (:db (session/snapshot (:session info))))
(def tx (datalog/db->tx-data db))

;; lo que graph-query contesta: filas y tiempo (1ª y 2ª corrida), y pull
(def expected
  (gq/with-db db
    (fn [q]
      (into {}
            (for [[k {:keys [vista vista-inputs]}] queries]
              (let [run #(let [t (System/nanoTime)
                               r (try (apply q vista vista-inputs)
                                      (catch Throwable e {:error (ex-message e)}))]
                           [r (ms t)])
                    [r a] (run)
                    [_ b] (run)
                    [_ c] (run)]
                [k {:rows (if (map? r) r (set (map vec r))) :ms [a b c]}]))))))
(spit-edn "expected.edn" expected)

;; tres publicaciones con el código de hoy (graph-store -> database)
(def top-file
  (key (apply max-key val
              (frequencies (keep #(when (= :observed (:how %)) (or (get-in % [:source :path]) (get-in % [:at :file])))
                                 (:propositions db))))))
(def db2 (gdb/retract-source-files db [top-file]))
(def moved-ids (set (take 50 (keep #(when (and (= :declared (:how %)) (integer? (get-in % [:at :line]))) (:id %))
                                   (:propositions db)))))
(def db3 (assoc db :propositions
                (mapv #(if (moved-ids (:id %)) (update-in % [:at :line] inc) %) (:propositions db))))
(def wm (fn [n] {:head (str "head-" n) :merkle-root (str "root-" n) :decl-fp (str "rules-" n) :files {}}))
(def store (gs/open-store {:dir (str out "/actual") :project "kimun" :branch "main"}))
(def pub-ms
  (vec (for [[n d] [[1 db] [2 db2] [3 db3]]]
         (let [t (System/nanoTime)]
           (gs/enqueue! store d {:watermark (wm n)})
           (gs-core/stored-db store)             ; espera a que el escritor termine
           (ms t)))))
(def store-error (gs/store-error store))
(gs/release-store! store)

(def ids (fn [d] (set (map :id (:propositions d)))))
(spit-edn "data.edn"
          {:propositions (:propositions db)
           :tx tx
           :relations (:relations db)
           :contexts (:contexts db)
           :db-keys (vec (sort-by str (keys db)))
           :top-file top-file
           :removed-ids (vec (sort (remove (ids db2) (ids db))))
           :moved-ids (vec (sort moved-ids))})

(prn {:open-ms open-ms
      :props (count (:propositions db))
      :tx-maps (count tx)
      :how (frequencies (map :how (:propositions db)))
      :relations (count (:relations db))
      :contexts-declared (count (:contexts db))
      :contexts-used (frequencies (map :context (:propositions db)))
      :distinct-rab (count (distinct (map (juxt :r :a :b) (:propositions db))))
      :db-keys (vec (sort-by str (keys db)))
      :top-file top-file
      :removed (- (count (:propositions db)) (count (:propositions db2)))
      :moved (count moved-ids)
      :publish-ms pub-ms
      :store-error store-error
      :graph-query (update-vals expected (fn [{:keys [rows ms]}]
                                           {:rows (if (map? rows) rows (count rows)) :ms ms}))})
(session/close! (:session info))
(shutdown-agents)
(System/exit 0)
