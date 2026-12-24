FILE:desk/tasks/task-deshacer-runtime-cada-parte-queda-en-un-brick-con-nombre-propio.md
---
sldb:
  by: agent
  at: '2026-12-24T06:28:04Z'
  authority: generated
  via: save_document_payload
id: task-deshacer-runtime-cada-parte-queda-en-un-brick-con-nombre-propio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-deshacer-ops-cada-parte-queda-en-un-brick-con-nombre-propio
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

# Deshacer runtime: cada parte queda en un brick con nombre propio

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks. Según la guía de Polylith un componente tiene un nombre que dice qué es y las capas sobran; ops, runtime y ports están cortados por rol técnico, y declare junta varias cosas. ops usa 21 bricks y por eso los projects cli, http y mcp llevan entre 33 y 36.

## Goal

_Describe the concrete result this task must produce._

El brick runtime no existe; cada parte vive en un componente que dice qué es.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/runtime, sus tests y referencias. Fuera: cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/sin-runtime, sobre main con ops ya repartido. runtime.plugins se parte en project-session (raíz y fuentes del proyecto, abrir la sesión, sincronización incremental, plugins de base) y plugin (eval, plugins, types, view, comandos declarados por el proyecto y sus herramientas MCP); safe-data va a envelope. runtime.workspace va a workspace, runtime.models a document-fields, runtime.stores a seen y runtime.pod a ports, de donde saldrá con tree-sitter en la tarea de ports. Los tests se mueven con su código y los projects http y mcp llevan solo los bricks que usan. Vigente es todo menos runs, desk, docs/v2/drafts y bitacora.md.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

components/runtime no existe y ningún archivo vigente nombra kimun.runtime.

FILE:instruccion
Cold-bundle de la tarea task-deshacer-runtime-cada-parte-queda-en-un-brick-con-nombre-propio: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
