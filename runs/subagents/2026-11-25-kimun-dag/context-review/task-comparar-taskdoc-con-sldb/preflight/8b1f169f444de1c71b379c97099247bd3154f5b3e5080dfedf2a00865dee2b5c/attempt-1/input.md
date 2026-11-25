FILE:desk/tasks/task-comparar-taskdoc-con-sldb.md
---
sldb:
  by: agent
  at: '2026-11-25T05:20:16Z'
  authority: generated
  via: create_document
id: task-comparar-taskdoc-con-sldb
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-finish-wip-leer-readers-by-class
pills: []
files: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
from_drawer: desk/drawer/tasks/task-compare-declare-about-with-the-sldb-edge-index-on-the-desk.md
---

# Comparar TaskDoc con SLDB

## Rationale

_Explain why this task exists or the business driver behind it._

Entregar un corte verificable del plan de Kimun.

## Goal

_Describe the concrete result this task must produce._

Comparar TaskDoc con SLDB

## Scope

_State what is in scope and what is out of scope._

Usar una copia fija del desk real y comparar ID, depends_on y current_node entre el lector Clojure y SLDB.

## Implementation Path

_Outline the expected implementation route or affected surface._

Usar una copia fija del desk real y comparar ID, depends_on y current_node entre el lector Clojure y SLDB.

## Validation

_List the checks required before this task can close._

- Guardar conteos y diff por archivo con campos ausentes, diferencias y errores de lectura.

## Done When

_Name the observable condition that makes the task complete._

Se conserva evidencia de esta prueba: Guardar conteos y diff por archivo con campos ausentes, diferencias y errores de lectura.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-comparar-taskdoc-con-sldb: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

