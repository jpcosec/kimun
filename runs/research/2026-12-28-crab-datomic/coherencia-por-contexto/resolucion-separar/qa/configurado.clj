(ns qa.configurado
  "QA según la configuración: lo que config/qa.yaml dice de QA."
  (:require [despliegue :refer [modo-de-autenticacion dice]]))

(def modos
  "Cómo se escribe cada modo en las fuentes y qué término es."
  {"oauth" 'OAuth "saml" 'SAML})

(reading (files "config/qa.yaml")
  (fn [doc]
    (when-let [[_ m] (re-find #"(?m)^\s+mode:\s*(\w+)" (:text doc))]
      (when-let [modo (modos m)]
        (dice (at "config/qa.yaml")
              (modo-de-autenticacion api-de-pagos modo))))))
