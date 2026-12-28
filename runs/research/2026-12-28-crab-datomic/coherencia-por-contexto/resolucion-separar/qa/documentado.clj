(ns qa.documentado
  "QA según la documentación: lo que el README dice de QA."
  (:require [despliegue :refer [modo-de-autenticacion dice]]))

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
