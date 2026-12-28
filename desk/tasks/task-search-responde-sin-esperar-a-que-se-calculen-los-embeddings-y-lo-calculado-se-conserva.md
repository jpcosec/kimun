---
sldb:
  by: agent
  at: '2026-12-28T04:08:03Z'
  authority: generated
  via: create_document
id: task-search-responde-sin-esperar-a-que-se-calculen-los-embeddings-y-lo-calculado-se-conserva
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

# search responde sin esperar a que se calculen los embeddings y lo calculado se conserva

## Rationale

_Explain why this task exists or the business driver behind it._

En un proyecto grande (clon de deskops) cada search tarda más de 120 s aunque el servicio esté caliente. El adaptador guarda los vectores solo al terminar todos; kimun corta a los 120 s y mata el proceso, así que nunca guarda nada, cada búsqueda repite el trabajo y termina en bm25.

## Goal

_Describe the concrete result this task must produce._

search responde en segundos desde la primera vez, con bm25 mientras falten vectores y con hybrid cuando estén, y ningún vector calculado se pierde.

## Scope

_State what is in scope and what is out of scope._

adapters/embeddings/kimun_embeddings.py, components/embeddings, components/search y sus tests; docs/v2/06 donde describe el ranker. Fuera: cambiar el modelo o el orden de la fusión.

## Implementation Path

_Outline the expected implementation route or affected surface._

El adaptador calcula por lotes y guarda cada lote; sigue calculando los pendientes entre pedidos. Un pedido por defecto no espera: si faltan vectores, contesta cuántos y search usa bm25 con un aviso. Un ranker pedido a mano sí espera. Los puntajes se calculan en el adaptador para no pasar miles de vectores por JSON.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

En el clon de deskops, primera search y siguientes bajo 5 s con el proyecto abierto; matar el adaptador a mitad conserva lo guardado; al completarse da hybrid con el mismo orden que antes. Tests de Python y JVM, lint, arch y poly verdes.
