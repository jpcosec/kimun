---
sldb:
  by: agent
  at: '2026-12-24T05:54:57Z'
  authority: generated
  via: create_document
id: task-partir-ports-en-git-tree-sitter-datalevin-y-host
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-deshacer-runtime-cada-parte-queda-en-un-brick-con-nombre-propio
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

# Partir ports en git, tree-sitter, datalevin y host

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks. Según la guía de Polylith un componente tiene un nombre que dice qué es y las capas sobran; ops, runtime y ports están cortados por rol técnico, y declare junta varias cosas. ops usa 21 bricks y por eso los projects cli, http y mcp llevan entre 33 y 36.

## Goal

_Describe the concrete result this task must produce._

El brick ports no existe: cada integración externa es su propio componente.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/ports, sus tests y referencias. Fuera: cambiar comportamiento y el motor de datos.

## Implementation Path

_Outline the expected implementation route or affected surface._

Se define al empezar. Candidatos: git (git y seen), tree-sitter, datalevin, host (hash, texto, ids y mapas perezosos), y contributor se junta con el brick contributor.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

components/ports no existe y ningún archivo vigente nombra kimun.ports.
