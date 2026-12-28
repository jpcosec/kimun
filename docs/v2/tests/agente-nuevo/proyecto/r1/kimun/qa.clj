(ns qa
  "El ambiente QA de la API de pagos: lo que sus fuentes dicen de él."
  (:require [despliegue :refer [modo-de-autenticacion dice]]
            [vocab.sh :as sh]))

(def modos
  "Cómo se escribe cada modo en las fuentes y qué término es."
  {"oauth" 'OAuth "saml" 'SAML})

(reading (files "README.md")
  (fn [doc]
    (doseq [s (:sections doc)
            :when (= "QA" (:title s))
            [_ m] (re-seq #"usa (\w+) como modo de autenticación" (:text s))
            :let [modo (modos (clojure.string/lower-case m))]
            :when modo]
      (dice (at "README.md" ["API de pagos" "QA"] {:type :paragraph :n 1})
            (modo-de-autenticacion api-de-pagos modo)))))

(reading (files "config/qa.yaml")
  (fn [doc]
    (when-let [[_ m] (re-find #"(?m)^\s+mode:\s*(\w+)" (:text doc))]
      (when-let [modo (modos m)]
        (dice (at "config/qa.yaml")
              (modo-de-autenticacion api-de-pagos modo))))))

;; La regla de modo único de QA: un servicio autentica con un solo modo en este ambiente.
(sh/NodeShape qa/ModoUnico
  {sh/targetClass despliegue/Servicio
   sh/property [{sh/path despliegue/modo-de-autenticacion sh/maxCount 1}]})
