---
sldb:
  by: agent
  at: '2026-12-28T12:09:48Z'
  authority: generated
  via: create_document
id: task-una-consulta-sparql-sobre-un-grafo-que-no-cambio-no-lo-vuelve-a-exportar
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# Una consulta SPARQL sobre un grafo que no cambió no lo vuelve a exportar

## Rationale

_Explain why this task exists or the business driver behind it._

Medido el 2026-12-28 en un clon de deskops con el servicio abierto: cada consulta tarda 8 a 9 s aunque sea trivial, porque kimun escribe de nuevo el grafo entero como RDF (133.783 tripletas) y lo manda completo al adaptador, que ya guarda el último cargado pero necesita el texto para reconocerlo.

## Goal

_Describe the concrete result this task must produce._

La segunda consulta sobre el mismo grafo no exporta ni envía el grafo.

## Scope

_State what is in scope and what is out of scope._

sparql, semantic-engine y el adaptador adapters/semantic. Mismas respuestas, con :looked igual salvo la hora.

## Implementation Path

_Outline the expected implementation route or affected surface._

Recordar la última exportación del mismo valor de db y los mismos contextos; preguntar al adaptador por la huella y mandar el texto solo cuando no la tiene. Revisar además qué parte de la primera exportación es trabajo repetido.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

La segunda consulta sobre el mismo grafo no llama a la exportación ni envía el texto; un cambio en el grafo o en los contextos sí exporta; un adaptador reiniciado recibe el grafo otra vez; mismas respuestas; memoria acotada a una exportación; tiempos antes y después medidos.
