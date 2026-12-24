FILE:desk/tasks/task-kimun-corre-en-la-jvm-con-su-suite-en-verde.md
---
sldb:
  by: agent
  at: '2026-12-24T03:44:27Z'
  authority: generated
  via: create_document
id: task-kimun-corre-en-la-jvm-con-su-suite-en-verde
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

# Kimun corre en la JVM con su suite en verde

## Rationale

_Explain why this task exists or the business driver behind it._

JP decidió el 2026-12-23 mover kimun a la JVM, como servicio si hace falta, y usar Polylith como lo define su guía; volver a Babashka se verá cuando esto esté probado y estable. Una corrida en copia (commit a73859e0) dio 9.935 comprobaciones buenas y 15 fallas en 5 archivos.

## Goal

_Describe the concrete result this task must produce._

La suite completa pasa en la JVM y sigue pasando en Babashka, con el mismo código.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/graph/src/kimun/graph/literal.cljc (iri-str? privada usada desde su interface), bases/cli/src/kimun/cli/commands/code.cljc (el worker de code eval se lanza con el ejecutable del proceso actual y supone bb), el error de --read-only que en la JVM llega como sci/error, bases/cli/test/kimun/cli/release_test.cljc, y un corredor de la suite en la JVM. Fuera: rendimiento, Datomic, distribución.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test
- suite completa en la JVM con cero fallas

## Done When

_Name the observable condition that makes the task complete._

Las dos corridas completas terminan con cero fallas y cero errores.

FILE:instruccion
Revisión en frío preflight de la tarea task-kimun-corre-en-la-jvm-con-su-suite-en-verde. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
