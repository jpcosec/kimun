(ns despliegue
  "Lo que se dice del despliegue de la API de pagos, sin ambiente: las relaciones que usan los ambientes."
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]))

(relation modo-de-autenticacion "El servicio A autentica con el modo B." {:kind :object})
(relation dice "El fragmento A de una fuente afirma la proposición B.")

(rdf/type despliegue/Servicio rdfs/Class)
(rdf/type api-de-pagos despliegue/Servicio)
