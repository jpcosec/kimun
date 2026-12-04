---
sldb:
  by: agent
  at: '2026-12-04T02:58:41Z'
  authority: generated
  via: save_document_payload
id: task-escritura-transaccional-de-varios-archivos-con-lock-y-rollback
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

# Escritura transaccional de varios archivos con lock y rollback

## Rationale

_Explain why this task exists or the business driver behind it._

Not provided.

## Goal

_Describe the concrete result this task must produce._

Garantizar escrituras multi-archivo atómicas con lock cooperativo, rollback ante fallo y registro prov:Activity

## Scope

_State what is in scope and what is out of scope._

kernel/projection/write.cljc, lib/declare/authoring.cljc, ops/sdk.cljc y tests

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint && bb test

## Done When

_Name the observable condition that makes the task complete._
