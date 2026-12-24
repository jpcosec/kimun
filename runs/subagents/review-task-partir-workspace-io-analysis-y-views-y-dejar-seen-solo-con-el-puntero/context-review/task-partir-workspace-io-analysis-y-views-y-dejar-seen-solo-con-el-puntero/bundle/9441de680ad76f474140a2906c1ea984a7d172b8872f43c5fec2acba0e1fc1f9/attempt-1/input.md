FILE:desk/tasks/task-partir-workspace-io-analysis-y-views-y-dejar-seen-solo-con-el-puntero.md
---
sldb:
  by: agent
  at: '2026-12-24T15:50:55Z'
  authority: generated
  via: create_document
id: task-partir-workspace-io-analysis-y-views-y-dejar-seen-solo-con-el-puntero
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/auditoria-bricks-2026-12-24.md
depends_on:
- task-borrar-los-bricks-y-funciones-que-nadie-usa-y-juntar-lo-repetido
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

# Partir workspace-io, analysis y views y dejar seen solo con el puntero

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): repo como Polylith ordenado, protegido por poly. Auditoría de cortes: docs/v2/drafts/auditoria-bricks-2026-12-24.md

## Goal

_Describe the concrete result this task must produce._

Cada uno de esos componentes trata de una sola cosa y su nombre lo dice.

## Scope

_State what is in scope and what is out of scope._

Dentro: puntos 2, 3, 6 y 10 de la auditoría. Fuera: action, base, markdown, notation, support, contract, project-session (quedan como están); cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/partir-workspace-io sobre la limpieza anterior. workspace-io: activity a journal, author a git, files y grep a project-files, edit a text-edit y provider con él. views: model, traversal y graph a graph-model; después analysis: analysis e io a graph-analysis, search al brick search y ast-compact a ast-compact; analysis desaparece. seen: eval-ro y eval-rw a project-session, write-project-file! a project-files. plugin pasa a llamarse session-command y trees, language-contract. Ese orden evita el ciclo entre graph-analysis y views.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

components/workspace-io, components/analysis, components/plugin y components/trees no existen; ningún componente que salga de ellos tiene más de dos interfaces.

FILE:instruccion
Cold-bundle de la tarea task-partir-workspace-io-analysis-y-views-y-dejar-seen-solo-con-el-puntero: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
