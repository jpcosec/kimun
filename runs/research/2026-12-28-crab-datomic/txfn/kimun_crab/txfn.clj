(ns kimun-crab.txfn
  "Función de transacción y predicado de entidad de la prueba (classpath + ion-config.edn)."
  (:require [datomic.client.api :as d]))

(defn expect-head
  "Aborta la transacción si la cabeza `k` no está en `expected`; si está, la mueve a `new`."
  [db k expected new]
  (let [now (ffirst (d/q '[:find ?t :in $ ?k :where [?h :head/key ?k] [?h :head/t ?t]] db k))]
    (if (= now expected)
      [{:head/key k :head/t new}]
      (throw (ex-info "la cabeza cambió" {:cognitect.anomalies/category :cognitect.anomalies/conflict
                                          :expected expected :found now})))))

(defn rab-complete?
  "Predicado de entidad: un RAB tiene r, a y b."
  [db eid]
  (let [m (d/pull db [:rab/r :rab/a :rab/b] eid)]
    (= 3 (count m))))
