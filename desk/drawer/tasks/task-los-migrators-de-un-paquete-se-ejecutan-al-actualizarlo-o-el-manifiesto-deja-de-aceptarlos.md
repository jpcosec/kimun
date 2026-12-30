---
sldb:
  by: agent
  at: '2026-12-30T18:21:24Z'
  authority: generated
  via: create_document
id: task-los-migrators-de-un-paquete-se-ejecutan-al-actualizarlo-o-el-manifiesto-deja-de-aceptarlos
status: deferred
summary: ''
tags:
- source:inbox
current_node: ''
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: ''
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Los :migrators de un paquete se ejecutan al actualizarlo, o el manifiesto deja de aceptarlos

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261230-151621-suggestion-pedido-de-legos-2026-12-30-sin-apuro-el-manifiesto-de-un-paquete-ace.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261230-151621-suggestion-pedido-de-legos-2026-12-30-sin-apuro-el-manifiesto-de-un-paquete-ace.md`.

## Scope

_State what is in scope and what is out of scope._

Pedido de legos (2026-12-30), sin apuro. El manifiesto de un paquete acepta :migrators en :provides (components/pkg/src/kimun/pkg/manifest.cljc línea 19, anillo 4), pero nada los ejecuta: hoy es una promesa que no se cumple. Caso real: una relación de un paquete pasó de texto a término y un proyecto que ya la tenía escrita dejó de abrir con el paquete nuevo; legos lo resolvió por su cuenta al actualizar un espacio, con copia previa y apartando lo que no se puede convertir. Falta diseñar: cuándo corre (un comando explícito, no al abrir), que muestre antes qué líneas cambiaría, que quede como actividad reversible, y qué hace con lo que no puede convertir. Si no se va a hacer, el manifiesto debe rechazar :migrators.

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
