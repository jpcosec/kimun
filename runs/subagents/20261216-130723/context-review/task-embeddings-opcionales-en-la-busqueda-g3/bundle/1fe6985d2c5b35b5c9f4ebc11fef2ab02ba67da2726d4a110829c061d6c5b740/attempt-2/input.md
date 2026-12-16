FILE:desk/tasks/task-embeddings-opcionales-en-la-busqueda-g3.md
---
sldb:
  by: agent
  at: '2026-12-16T11:25:10Z'
  authority: generated
  via: create_document
id: task-embeddings-opcionales-en-la-busqueda-g3
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Embeddings opcionales en la búsqueda (G3)

## Rationale

_Explain why this task exists or the business driver behind it._

Dueño 2026-12-16: «Sí: embeddings sobre anclas dentro de kimun» + «embeddings es opcional (igual que jev) pero tienen que ofrecerse y usarse apenas esten activos». Hoy search-terms es solo BM25 y cada hit trae :ranker "bm25".

## Goal

_Describe the concrete result this task must produce._

Un adaptador opcional de embeddings (modelo multilingüe, proceso externo como el adaptador semántico) que, cuando está instalado y activo, rankea search-terms por similitud (o combinado con BM25) y marca :ranker "embedding"; sin él, todo sigue en BM25 sin cambios.

## Scope

_State what is in scope and what is out of scope._

adapters/ (nuevo adaptador opcional, p.ej. adapters/embeddings con su venv), components/ops/src/kimun/ops/sdk/corpus.cljc (elegir ranker), caché de vectores por término/ancla regenerable, CLI/MCP/HTTP/Python sin cambio de forma; elegir y documentar el modelo. Fuera: obligatoriedad (debe ser opcional).

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.ops.search

## Done When

_Name the observable condition that makes the task complete._

Con el adaptador activo, search-terms devuelve :ranker "embedding" y el set de tutor_apoe se puede medir con search --eval; sin el adaptador, los tests actuales siguen verdes y :ranker es "bm25"; bb lint y tests de kimun.ops verdes.

FILE:instruccion
Cold-bundle de la tarea task-embeddings-opcionales-en-la-busqueda-g3: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.ops.search

