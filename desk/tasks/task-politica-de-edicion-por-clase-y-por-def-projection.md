---
sldb:
  by: agent
  at: '2026-12-04T03:39:33Z'
  authority: generated
  via: save_document_payload
id: task-politica-de-edicion-por-clase-y-por-def-projection
status: resolved
summary: ''
tags: []
current_node: ritual-execution
history:
- resolved-by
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

# Política de edición por clase y por def-projection

## Rationale

_Explain why this task exists or the business driver behind it._

Not provided.

## Goal

_Describe the concrete result this task must produce._

Permitir políticas :decide por :class o :projection además de la global, y :edit-policy declarativa en def-projection

## Scope

_State what is in scope and what is out of scope._

kernel/graph/db.cljc, kernel/action/hooks.cljc, lib/models/projection.cljc, ops/sdk.cljc y tests

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint && bb test

## Done When

_Name the observable condition that makes the task complete._
