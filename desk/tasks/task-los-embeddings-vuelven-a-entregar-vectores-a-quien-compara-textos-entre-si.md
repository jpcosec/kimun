---
sldb:
  by: agent
  at: '2026-12-30T02:50:23Z'
  authority: generated
  via: create_document
id: task-los-embeddings-vuelven-a-entregar-vectores-a-quien-compara-textos-entre-si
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

# Los embeddings vuelven a entregar vectores a quien compara textos entre sí

## Rationale

_Explain why this task exists or the business driver behind it._

El cambio que hizo que search no espere embeddings (ea0fb73a) reemplazó kimun.embeddings.interface/embedder por scorer, que solo compara una pregunta contra textos. legos compara textos entre sí (une nombres iguales, agrupa) y necesita los vectores: con main no carga legos.world.core y no puede subir de versión. JP lo aprobó el 2026-12-29.

## Goal

_Describe the concrete result this task must produce._

kimun.embeddings.interface ofrece embedder, (fn [texts] vectores), junto a scorer.

## Scope

_State what is in scope and what is out of scope._

El adaptador adapters/embeddings y el brick embeddings. scorer y search no cambian de comportamiento. Nada de legos se toca.

## Implementation Path

_Outline the expected implementation route or affected surface._

El adaptador acepta un pedido de textos sin query y contesta vectors, o pending si faltan, con el mismo cache y el mismo cálculo por lotes que score. embedder espera los pendientes hasta su plazo. Registrarlo como función con consumidor externo legos en scripts/arch_exceptions.edn.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

embedder da un vector por texto, en orden y con norma 1; nil sin adaptador, si falla o si vence el plazo; lo calculado queda guardado; scorer y search dan lo mismo que antes; tests del adaptador y del brick sin descargar el modelo; bb arch sin violaciones nuevas.
