FILE:desk/tasks/task-declaration-conserva-la-razon-de-una-proposicion-repetida-y-la-funcion-de-un-hook.md
---
sldb:
  by: agent
  at: '2026-12-24T20:48:05Z'
  authority: generated
  via: create_document
id: task-declaration-conserva-la-razon-de-una-proposicion-repetida-y-la-funcion-de-un-hook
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

# declaration conserva la razón de una proposición repetida y la función de un hook

## Rationale

_Explain why this task exists or the business driver behind it._

kimun.declaration descarta la :reason y el :replaces de una proposición que ya estaba escrita, y la :run de los hooks. session conserva las dos cosas: sin esto no puede apoyarse en declaration como único evaluador.

## Goal

_Describe the concrete result this task must produce._

Cada repetición guarda su :reason y su :replaces en :also-at, y hook-fns entrega la función de cada hook desde los resultados de read-project.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declaration (core.cljc, interface.cljc y sus tests) y el test de paridad. Fuera: session, las consultas durante la carga, la procedencia del ns y las funciones auxiliares importadas.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/evaluador-unico. En core.cljc, emit-nodes! agrega la nota de la forma (:reason, :replaces) a la entrada de :also-at; def-hook! guarda (:run spec) en :hook-fns del estado del archivo, evaluate-file lo pone en la metadata del resultado, y la función pública (hook-fns results) devuelve {nombre función}, igual que command-handlers. La :spec del hook sigue sin :run. En parity_test.cljc el caso de la :reason repetida pasa de diferencia conocida a la entrada común.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.declaration kimun.project-session.parity-test
- scripts/test_jvm.sh kimun.declaration kimun.project-session.parity-test

## Done When

_Name the observable condition that makes the task complete._

Los dos evaluadores dan la misma :also-at para una repetición con :reason, y un test llama a la función de un hook obtenida con hook-fns.

FILE:instruccion
Cold-bundle de la tarea task-declaration-conserva-la-razon-de-una-proposicion-repetida-y-la-funcion-de-un-hook: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
