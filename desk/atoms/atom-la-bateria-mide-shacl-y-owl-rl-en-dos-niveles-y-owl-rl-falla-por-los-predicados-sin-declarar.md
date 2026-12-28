---
sldb:
  by: agent
  at: '2026-12-28T16:36:33Z'
  authority: generated
  via: create_document
id: atom-la-bateria-mide-shacl-y-owl-rl-en-dos-niveles-y-owl-rl-falla-por-los-predicados-sin-declarar
title: La batería mide SHACL y OWL RL en dos niveles, y OWL RL falla por los predicados
  sin declarar
five_wh_one_plus: what
tags: []
pointers: []
---

# La batería mide SHACL y OWL RL en dos niveles, y OWL RL falla por los predicados sin declarar

## Answer

kimun languages corre SHACL y OWL RL en los niveles representa y conserva el significado, contra rdflib, pyshacl y owlrl. SHACL pasa los dos: las formas quedan escritas como proposiciones, vuelven isomorfas, pyshacl da el mismo reporte con lo que vuelve y el reporte mismo va y vuelve. OWL RL falla los dos con el caso tal como está escrito: un predicado que solo aparece con rdfs:domain u owl:inverseOf, sin declararse propiedad, pierde sus hechos al traducirse (el mismo hallazgo que RDF nivel 1); con los predicados declarados, los axiomas vuelven isomorfos y owlrl deduce lo mismo, listas incluidas. El control de mundo abierto mide que una pertenencia no afirmada queda desconocida y que afirmarla no retira deducciones; no mide que nada la niegue. El nivel ejecuta igual de ambos sigue sin caso y delegado.
