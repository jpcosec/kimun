FILE:desk/tasks/task-deshacer-ops-cada-parte-queda-en-un-brick-con-nombre-propio.md
---
sldb:
  by: agent
  at: '2026-12-24T05:54:28Z'
  authority: generated
  via: create_document
id: task-deshacer-ops-cada-parte-queda-en-un-brick-con-nombre-propio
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
closeout_evidence:
- tests
- commit
---

# Deshacer ops: cada parte queda en un brick con nombre propio

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks. Según la guía de Polylith un componente tiene un nombre que dice qué es y las capas sobran; ops, runtime y ports están cortados por rol técnico, y declare junta varias cosas. ops usa 21 bricks y por eso los projects cli, http y mcp llevan entre 33 y 36.

## Goal

_Describe the concrete result this task must produce._

El brick ops no existe: cada una de sus partes vive en un componente que dice qué es, sin cambiar lo que hace kimun.

## Scope

_State what is in scope and what is out of scope._

Dentro: mover y renombrar código de components/ops, sus tests y sus referencias en código y docs vigentes. Fuera: cambiar comportamiento, la CLI o el formato de las respuestas; runtime, ports y declare.

## Implementation Path

_Outline the expected implementation route or affected surface._

Bricks nuevos: envelope (ops.envelope), contributor (ops.contrib), include (ops.include), sldb-v1 (ops.ingest), vocabulary (ops.vocab y ops.grammar), declaration-files (ops.declare), search (ops.sdk.corpus), reference (resolve-reference de ops.sdk), project-writer (de ops.sdk: hooks al escribir, guarded-save!, guarded-save-many!, add-declaration!) y sdk (el resto de ops.sdk). ops.pdf va a pdf y ops.pkg a pkg. vocabulary y declaration-files son bricks propios porque usan session y workspace-io, que ya dependen de rdf y declare: dentro de ellos habría un ciclo. Los tests se mueven con su código.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

components/ops no existe, ningún archivo vigente nombra kimun.ops, y poly check y las dos suites pasan.

FILE:instruccion
Cold-bundle de la tarea task-deshacer-ops-cada-parte-queda-en-un-brick-con-nombre-propio: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
