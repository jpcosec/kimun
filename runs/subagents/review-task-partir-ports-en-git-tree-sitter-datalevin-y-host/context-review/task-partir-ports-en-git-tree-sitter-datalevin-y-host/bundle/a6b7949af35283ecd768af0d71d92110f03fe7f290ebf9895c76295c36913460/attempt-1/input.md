FILE:desk/tasks/task-partir-ports-en-git-tree-sitter-datalevin-y-host.md
---
sldb:
  by: agent
  at: '2026-12-24T07:03:25Z'
  authority: generated
  via: save_document_payload
id: task-partir-ports-en-git-tree-sitter-datalevin-y-host
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-deshacer-runtime-cada-parte-queda-en-un-brick-con-nombre-propio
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

# Partir ports en git, tree-sitter, datalevin y host

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks. Según la guía de Polylith un componente tiene un nombre que dice qué es y las capas sobran; ops, runtime y ports están cortados por rol técnico, y declare junta varias cosas. ops usa 21 bricks y por eso los projects cli, http y mcp llevan entre 33 y 36.

## Goal

_Describe the concrete result this task must produce._

El brick ports no existe: cada integración externa es su propio componente.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/ports, sus tests y referencias. Fuera: cambiar comportamiento y el motor de datos.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/sin-ports, sobre main sin runtime. ports.git y ports.seen van a git; ports.treesitter a tree-sitter; ports.pod se borra porque solo repetía funciones de treesitter; ports.datalevin a datalevin; core, default, hash, lazy, text y ulid a host, con una sola interface; ports.contracts a contract; ports.exec a action, que corre los hooks; ports.contributor a contributor. Los tests se mueven con su código y se actualizan las referencias en código, scripts y docs vigentes (todo menos runs, desk, docs/v2/drafts y bitacora.md).

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

components/ports no existe y ningún archivo vigente nombra kimun.ports.

FILE:instruccion
Cold-bundle de la tarea task-partir-ports-en-git-tree-sitter-datalevin-y-host: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
