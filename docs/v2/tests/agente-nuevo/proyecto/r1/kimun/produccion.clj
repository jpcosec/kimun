(ns produccion
  "El ambiente Producción de la API de pagos: lo que sus fuentes dicen de él."
  (:require [despliegue :refer [modo-de-autenticacion dice]]))

(def modos
  "Cómo se escribe cada modo en las fuentes y qué término es."
  {"oauth" 'OAuth "saml" 'SAML})

(reading (files "README.md")
  (fn [doc]
    (doseq [s (:sections doc)
            :when (= "Producción" (:title s))
            [_ m] (re-seq #"usa (\w+) como modo de autenticación" (:text s))
            :let [modo (modos (clojure.string/lower-case m))]
            :when modo]
      (dice (at "README.md" ["API de pagos" "Producción"] {:type :paragraph :n 1})
            (modo-de-autenticacion api-de-pagos modo)))))

(reading (files "config/produccion.yaml")
  (fn [doc]
    (when-let [[_ m] (re-find #"(?m)^\s+mode:\s*(\w+)" (:text doc))]
      (when-let [modo (modos m)]
        (dice (at "config/produccion.yaml")
              (modo-de-autenticacion api-de-pagos modo))))))
