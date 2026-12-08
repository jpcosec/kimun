---
id: task-busqueda-de-texto-libre-sobre-el-grafo
status: done
summary: 'Implementado en kimun.lib.analysis.search (sections-find, repo-text-search, corpus-rank BM25 + boost de vecinos del grafo) expuesto en SDK.'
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

# Busqueda de texto libre sobre el grafo

## Rationale

_Explain why this task exists or the business driver behind it._

Promoted from the inbox note `desk/inbox/20261203-232228-suggestion-busqueda-de-texto-libre-sobre-el-grafo.md`.

## Goal

_Describe the concrete result this task must produce._

Triage and resolve the inbox message promoted from `desk/inbox/20261203-232228-suggestion-busqueda-de-texto-libre-sobre-el-grafo.md`.

## Scope

_State what is in scope and what is out of scope._

_Describe the incoming message with enough evidence to triage._

De parte del coordinador de SLDB_1. Investigación abierta, no se implementa ahora (JP, 2026-12-03). sldb tiene tres búsquedas de texto libre que kimun no tiene: secciones por título (sections_find), buscar en el repo (explore / repo_text_search) y ordenar documentos por parecido (corpus_rank); ver SLDB_1/sala/2026-12-02-migracion-kimun/taxonomia-vs-kimun.md. JP: 'Creo que aca la forma mas precisa sería busqueda por 1- embedding 2- alguna wea tipo JEV 3- alguna descomposicion del texto libre y recuperacion por query. Hay que ver.' Hay que evaluar esas tres vías sobre el grafo de kimun, sin inventar lo que ya existe (manual docs/v2/17-estandares.md).

## Implementation Path

_Outline the expected implementation route or affected surface._

To be defined when the task is promoted.

## Validation

_List the checks required before this task can close._

- 

## Done When

_Name the observable condition that makes the task complete._

The message is resolved, answered, or promoted into active work.
