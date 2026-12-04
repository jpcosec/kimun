---
sldb:
  by: agent
  at: '2026-12-04T02:19:09Z'
  authority: generated
  via: save_document_payload
id: task-tolerancia-ante-archivos-de-declaraciones-rotos-o-faltantes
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

# Tolerancia ante archivos de declaraciones rotos o faltantes

## Rationale

_Explain why this task exists or the business driver behind it._

Not provided.

## Goal

_Describe the concrete result this task must produce._

Aislar archivos .clj rotos y :include-files faltantes sin abortar la carga del proyecto

## Scope

_State what is in scope and what is out of scope._

declare/read-project-tolerant, session :tolerant?, plugins y tests

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint && bb test

## Done When

_Name the observable condition that makes the task complete._
