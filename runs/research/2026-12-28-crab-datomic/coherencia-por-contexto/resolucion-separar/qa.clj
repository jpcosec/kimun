(ns qa
  "El ambiente QA de la API de pagos. Para la medida de «separar en contextos»: aquí queda solo la
   regla; lo que dice cada fuente pasa a un discurso propio, más fino (qa.documentado y qa.configurado)."
  (:require [despliegue]
            [vocab.sh :as sh]))

;; La regla de modo único de QA: un servicio autentica con un solo modo en este ambiente.
(sh/NodeShape qa/ModoUnico
  {sh/targetClass despliegue/Servicio
   sh/property [{sh/path despliegue/modo-de-autenticacion sh/maxCount 1}]})
