FILE:desk/tasks/task-test-de-paridad-entre-los-dos-evaluadores-de-declaraciones.md
---
sldb:
  by: agent
  at: '2026-12-24T19:55:07Z'
  authority: generated
  via: create_document
id: task-test-de-paridad-entre-los-dos-evaluadores-de-declaraciones
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/analisis-declaraciones-y-lectores-db.md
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

# Test de paridad entre los dos evaluadores de declaraciones

## Rationale

_Explain why this task exists or the business driver behind it._

declaration y session evalúan el mismo lenguaje por separado y ningún test los compara. Antes de dejar uno solo hay que fijar qué hace hoy cada uno.

## Goal

_Describe the concrete result this task must produce._

Un test da el mismo texto a kimun.declaration y a kimun.session, exige que den lo mismo donde hoy coinciden y anota lo que da cada lado donde hoy difieren.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/project-session/test/kimun/project_session/parity_test.cljc. Fuera: cambiar código de src; elegir cuál de los dos comportamientos queda.

## Implementation Path

_Outline the expected implementation route or affected surface._

Worktree propio, un archivo de test nuevo. Entradas: las declaraciones de este repo, un texto que use cada forma del lenguaje, y los casos de la tabla de diferencias del borrador, con el valor o tipo de error de cada lado.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.project-session.parity-test
- scripts/test_jvm.sh kimun.project-session.parity-test

## Done When

_Name the observable condition that makes the task complete._

El test pasa en Babashka y en la JVM; si uno de los dos lados cambia en un caso de la tabla, el test falla y nombra el caso.

FILE:instruccion
Revisión en frío preflight de la tarea task-test-de-paridad-entre-los-dos-evaluadores-de-declaraciones. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
