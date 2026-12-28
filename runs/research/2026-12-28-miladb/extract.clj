;; Extrae las proposiciones reales del repo (sesión en memoria) como tx-data de
;; `kimun.datom-mapping`, más los anchorings, y lo que `graph-query` (Datomic :mem)
;; contesta a las consultas de queries.edn. Uso, desde la copia temporal del repo:
;;   clojure -J-Xmx2g -M:dev <este archivo> OUT <queries.edn>
(require '[clojure.edn :as edn]
         '[kimun.project-session.interface :as ps]
         '[kimun.session.interface.session :as session]
         '[kimun.datom-mapping.interface.datalog :as datalog]
         '[kimun.graph-query.interface :as gq])

(def out (first *command-line-args*))
(def queries (edn/read-string (slurp (second *command-line-args*))))
(defn ms [t] (long (/ (- (System/nanoTime) t) 1e6)))

(def t0 (System/nanoTime))
(def info (ps/open-project-session (System/getProperty "user.dir") {:memory true}))
(def open-ms (ms t0))
(def db (:db (session/snapshot (:session info))))
(def t1 (System/nanoTime))
(def tx (datalog/db->tx-data db))
(def tx-ms (ms t1))

(def anchorings
  (vec (for [{:keys [id at how by also-at]} (:propositions db)
             [i e] (map-indexed vector (cons (assoc at :how how :by by) also-at))
             :when (:file e)]
         (into {} (remove (comp nil? val))
               {:anchoring/id (str id "#" i)
                :anchoring/prop [:prop/id id]
                :anchoring/file (:file e)
                :anchoring/line (when (integer? (:line e)) (long (:line e)))
                :anchoring/how (:how e)
                :anchoring/by (some-> (:by e) str)
                :anchoring/reason (some-> (:reason e) str)
                :anchoring/replaces (some-> (:replaces e) str)}))))

(def strings (for [m (concat tx anchorings) v (vals m) s (if (coll? v) v [v]) :when (string? s)] s))
(def stats
  {:open-ms open-ms :tx-data-ms tx-ms
   :props (count (:propositions db)) :tx-maps (count tx) :anchorings (count anchorings)
   :how (frequencies (map :how (:propositions db)))
   :relations (count (:relations db))
   :max-string-chars (apply max (map count strings))
   :max-string-utf8 (apply max (map #(alength (.getBytes ^String % "UTF-8")) strings))
   :strings>4096-chars (count (filter #(< 4096 (count %)) strings))
   :strings>16384-bytes (count (filter #(< 16384 (alength (.getBytes ^String % "UTF-8"))) strings))
   :top-relations (take 12 (sort-by (comp - val) (frequencies (map :r (:propositions db)))))
   :kinds (frequencies (keep :entity/kind tx))
   :top-source-files (take 5 (sort-by (comp - val)
                                      (frequencies (keep :prop/source-file (filter #(= :observed (:proposition/how %)) tx)))))})

(binding [*print-length* nil *print-level* nil]
  (spit (str out "/data.edn") (pr-str {:schema datalog/kimun-schema :tx tx :anchorings anchorings})))

;; lo que graph-query contesta: filas esperadas y tiempo (1ª y 2ª corrida)
(def expected
  (gq/with-db db
    (fn [q]
      (into {}
            (for [[k {:keys [kimun inputs]}] queries]
              (let [run #(let [t (System/nanoTime)
                               r (try (apply q kimun inputs)
                                      (catch Throwable e {:error (ex-message e)}))]
                           [r (/ (- (System/nanoTime) t) 1e6)])
                    [r a] (run)
                    [_ b] (run)]
                [k {:rows (if (map? r) r (set (map vec r))) :ms [a b]}]))))))
(binding [*print-length* nil *print-level* nil]
  (spit (str out "/expected.edn") (pr-str expected)))
(prn (assoc stats :graph-query (update-vals expected (fn [{:keys [rows ms]}]
                                                      {:rows (if (map? rows) rows (count rows))
                                                       :ms (mapv #(/ (Math/round (* 10.0 %)) 10.0) ms)}))))
(session/close! (:session info))
(shutdown-agents)
(System/exit 0)
