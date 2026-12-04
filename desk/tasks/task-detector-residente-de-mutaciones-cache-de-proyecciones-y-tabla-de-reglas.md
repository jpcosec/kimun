---
sldb:
  by: agent
  at: '2026-12-04T03:40:52Z'
  authority: generated
  via: create_document
id: task-detector-residente-de-mutaciones-cache-de-proyecciones-y-tabla-de-reglas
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
---

# Detector residente de mutaciones, caché de proyecciones y tabla de reglas

## Rationale

_Explain why this task exists or the business driver behind it._

Not provided.

## Goal

_Describe the concrete result this task must produce._

Mantener sesión viva con detección incremental de 5 eventos, caché por blob en proyecciones, tabla cerrada mutación x clase -> acción con idempotencia, puente SCXML y deshacer append-only

## Scope

_State what is in scope and what is out of scope._

kernel/graph/db.cljc, kernel/support/support.cljc, kernel/action/rules.cljc, lib/models/projection.cljc, ops/detector.cljc, ops/sdk.cljc, face/cli/commands/stores.cljc, face/http/core.cljc y tests

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint && bb test

## Done When

_Name the observable condition that makes the task complete._
