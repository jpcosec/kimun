(ns consistencia
  "Prueba para el borrador D9: una regla que compara ambientes, escrita en un contexto que ve a los dos.
   No es parte del ejemplo: `medir.sh` se corre sobre una copia del proyecto con este archivo en kimun/."
  (:require [despliegue :refer [modo-de-autenticacion]]
            qa
            produccion
            [vocab.sh :as sh]))

;; QA y Producción usan el mismo modo: entre los dos, un solo modo por servicio.
(sh/NodeShape consistencia/MismoModo
  {sh/targetClass despliegue/Servicio
   sh/property [{sh/path despliegue/modo-de-autenticacion sh/maxCount 1}]})
