---
sldb:
  by: agent
  at: '2026-12-24T05:54:42Z'
  authority: generated
  via: create_document
id: task-deshacer-runtime-cada-parte-queda-en-un-brick-con-nombre-propio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-deshacer-ops-cada-parte-queda-en-un-brick-con-nombre-propio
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

# Deshacer runtime: cada parte queda en un brick con nombre propio

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks. Según la guía de Polylith un componente tiene un nombre que dice qué es y las capas sobran; ops, runtime y ports están cortados por rol técnico, y declare junta varias cosas. ops usa 21 bricks y por eso los projects cli, http y mcp llevan entre 33 y 36.

## Goal

_Describe the concrete result this task must produce._

El brick runtime no existe; cada parte vive en un componente que dice qué es.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/runtime, sus tests y referencias. Fuera: cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Se define al empezar, midiendo dependencias como en ops: plugins (cargar la sesión de un proyecto), workspace (el proyecto abierto en memoria), models, stores (lo visto en git) y pod.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

components/runtime no existe y ningún archivo vigente nombra kimun.runtime.
