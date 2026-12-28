;; Lo que el cambio da por cierto de Datomic Local, probado antes de escribirlo.
;;   clojure -Sdeps '{:deps {com.datomic/local {:mvn/version "1.0.301"}}}' -M probar.clj
(require '[datomic.client.api :as d] '[clojure.string :as str])
(defn err-of [f]
  (try (f) :ok
       (catch Throwable e
         (let [chain (take-while some? (iterate ex-cause e))]
           {:msg (str/join " <- " (distinct (map #(let [m (str (ex-message %))] (subs m 0 (min 160 (count m)))) chain)))
            :data (select-keys (or (some ex-data chain) {}) [:cognitect.anomalies/category :db/error])}))))
(def cl (d/client {:server-type :datomic-local :system "probar" :storage-dir :mem}))
(d/create-database cl {:db-name "x"})
(def conn (d/connect cl {:db-name "x"}))
(defn tx! [data] (d/transact conn {:tx-data (vec data)}))
(defn q [query & args] (d/q {:query query :args (vec args) :limit -1}))
(defn t-now [] (:t (d/db conn)))
(defn attr [i t & [u]] (cond-> {:db/ident i :db/valueType (keyword "db.type" (name t)) :db/cardinality :db.cardinality/one}
                         u (assoc :db/unique (keyword "db.unique" (name u)))))
(tx! [(attr :head/key :string :identity) (attr :head/t :long) (attr :head/batch :string)
      (attr :pub/batch :string :value)
      (attr :entity/id :string :identity) (attr :prop/id :string :identity) (attr :prop/a :ref) (attr :n/v :long)])
(tx! [{:head/key "h"}])
(defn publish [expect batch ops]
  (let [new (inc (t-now))]
    (:t (:db-after (tx! (concat ops [{:db/id "datomic.tx" :pub/batch batch}
                                     {:head/key "h" :head/batch batch}
                                     [:db/cas [:head/key "h"] :head/t expect new]]))))))
(println "t antes" (t-now))
(def t1 (publish nil "b1" [{:db/id "x" :entity/id "prop:x" :prop/id "x"} {:entity/id "prop:y" :prop/id "y" :prop/a "x"}]))
(println "pub 1 t" t1 "head" (q '[:find ?t ?b :where [?h :head/key "h"] [?h :head/t ?t] [?h :head/batch ?b]] (d/db conn)))
(println "cabeza vieja:" (err-of #(publish nil "b2" [{:entity/id "z"}])) "· t" (t-now))
(println "lote repetido, cabeza correcta:" (err-of #(publish t1 "b1" [{:entity/id "z"}])) "· t" (t-now))
(println "lote repetido y cabeza vieja:" (err-of #(publish nil "b1" [{:entity/id "z"}])) "· t" (t-now))
(def t2 (publish t1 "b2" [{:entity/id "w"}]))
(println "pub 2 t" t2 "= inc" (inc t1) "· quedó z:" (q '[:find ?e :where [?e :entity/id "z"]] (d/db conn)))
(println "t del lote b1 por history:"
         (q '[:find ?t :in $ ?b :where [?tx :pub/batch ?b] [?h :head/t ?t ?tx true]] (d/history (d/db conn)) "b1"))
(println "retractEntity y volver a decir la entidad en la misma tx:"
         (err-of #(tx! [[:db/retractEntity [:prop/id "x"]] {:entity/id "prop:x"}])))
(println "retractEntity x; y pierde su ref:" (do (tx! [[:db/retractEntity [:prop/id "x"]]])
                                                 (d/pull (d/db conn) '[*] [:prop/id "y"])))
(println "retractEntity de un lookup ref que no existe:" (err-of #(tx! [[:db/retractEntity [:prop/id "nadie"]]])))
(println "datoms sobre as-of t1:" (count (d/datoms (d/as-of (d/db conn) t1) {:index :aevt :components [:entity/id] :limit -1}))
         "· ahora:" (count (d/datoms (d/db conn) {:index :aevt :components [:entity/id] :limit -1})))
(doseq [n [20000 30000]]
  (println "tx de" n "entidades (" (* 4 n) "datoms aprox.):"
           (err-of #(tx! (for [i (range n)] {:entity/id (str n "-" i) :n/v i})))))
(let [es (map first (q '[:find ?e :where [?e :n/v]] (d/db conn)))]
  (println "retractEntity de" (count es) "entidades en una tx:" (err-of #(tx! (for [e es] [:db/retractEntity e])))))
(shutdown-agents)
