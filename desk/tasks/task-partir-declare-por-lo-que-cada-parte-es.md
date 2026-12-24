---
sldb:
  by: agent
  at: '2026-12-24T05:55:11Z'
  authority: generated
  via: create_document
id: task-partir-declare-por-lo-que-cada-parte-es
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on:
- task-partir-ports-en-git-tree-sitter-datalevin-y-host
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

# Partir declare por lo que cada parte es

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): corregir los bricks. Según la guía de Polylith un componente tiene un nombre que dice qué es y las capas sobran; ops, runtime y ports están cortados por rol técnico, y declare junta varias cosas. ops usa 21 bricks y por eso los projects cli, http y mcp llevan entre 33 y 36.

## Goal

_Describe the concrete result this task must produce._

declare deja de juntar once interfaces: cada cosa es su propio componente.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declare, sus tests y referencias. Fuera: cambiar comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

Se define al empezar, midiendo dependencias. Candidatos: proposition, declaration-reader, declaration-writer y doc-generator.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

Ningún componente que salga de declare tiene más de dos interfaces.
