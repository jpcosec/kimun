# Tarea task-medir-miladb-con-las-proposiciones-reales-contra-database-sobre-datomic-local para executor

Agente: deskops-e-72afd53bf471
Rama: deskops/deskops-e-72afd53bf471
Copia de trabajo: .worktrees/deskops-e-72afd53bf471
run_dir: runs/subagents/run-deskops-e-72afd53bf471

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T03:45:07Z'
  authority: generated
  via: create_document
id: task-medir-miladb-con-las-proposiciones-reales-contra-database-sobre-datomic-local
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/research/2026-12-28-miladb/PRELIMINAR.md
- docs/v2/drafts/diseno-database-datomic.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Medir MilaDB con las proposiciones reales contra database sobre Datomic Local

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-28) pide evaluar MilaDB como motor del grafo. La spec del grafo contextual admite «Datomic o motor equivalente» y diseno-database-datomic.md mide los costos de Datomic Local (conectar 4–7 s, 1 GB de RSS, 4096 caracteres por string, sin bb). La prueba preliminar con datos sintéticos encontró fallas: el agregado no agrupa, StackOverflow en una regla recursiva grande, sin :db/cas y sin bb.

## Goal

_Describe the concrete result this task must produce._

Un borrador con las mismas medidas de diseno-database-datomic.md hechas sobre MilaDB con las proposiciones reales del repo, y una recomendación: adoptar, esperar (con qué condiciones) o descartar.

## Scope

_State what is in scope and what is out of scope._

Dentro: docs/v2/drafts/evaluacion-miladb.md y scripts de prueba en runs/research/2026-12-28-miladb, sobre una copia temporal. Fuera: tocar código del producto, agregar MilaDB a deps.edn o versions.edn, escribir un adaptador en components.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/research/2026-12-28-miladb/PRELIMINAR.md y docs/v2/drafts/diseno-database-datomic.md. Clonar MilaDB (commit 2c9fe40) en un directorio temporal. Extraer las proposiciones reales como en la prueba de Datomic y cargarlas con el mismo esquema. Medir: carga, las cinco consultas (count-by-rel, join-anchor, two-hop, declared, not-clause) comparando filas con graph-query, regla recursiva, pull, retract de un archivo, with, as-of, history, reabrir en otro proceso, dos procesos a la vez, RSS y tamaño en disco. Confirmar o descartar cada falla de la prueba preliminar con un caso mínimo. Decir qué pide kimun.database.interface (publish! con cabeza esperada, with-ops, q, pull) que MilaDB no da.

## Validation

_List the checks required before this task can close._

- test -f docs/v2/drafts/evaluacion-miladb.md
- bb lint

## Done When

_Name the observable condition that makes the task complete._

El borrador existe, con el comando y la salida de cada medida, la tabla comparada con Datomic Local y la recomendación.

## Contexto

References:
- runs/research/2026-12-28-miladb/PRELIMINAR.md
- docs/v2/drafts/diseno-database-datomic.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
