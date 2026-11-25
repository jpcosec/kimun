FILE:desk/tasks/task-integrar-demo-web-de-kimun.md
---
sldb:
  by: agent
  at: '2026-11-25T05:19:34Z'
  authority: generated
  via: create_document
id: task-integrar-demo-web-de-kimun
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Integrar demo web de Kimun

## Rationale

_Explain why this task exists or the business driver behind it._

Establecer la base verificable de la migración web.

## Goal

_Describe the concrete result this task must produce._

Integrar fb6dff6b en main.

## Scope

_State what is in scope and what is out of scope._

Solo el prototipo existente.

## Implementation Path

_Outline the expected implementation route or affected surface._

Verificar ascendencia, integrar por avance rápido y ejecutar la demo.

## Validation

_List the checks required before this task can close._

- npm ci y npm run build en prototypes/kimun-web
- Recorrer Versiones → Restauración → Guía de trabajo → anclaje de origen

## Done When

_Name the observable condition that makes the task complete._

El commit está en main, el build pasa y el recorrido queda documentado.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-integrar-demo-web-de-kimun: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

