---
sldb:
  by: agent
  at: '2026-12-04T01:39:11Z'
  authority: generated
  via: save_document_payload
id: task-base-persistente-incremental-e-intercambiable-en-anillo-2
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

# Base persistente incremental e intercambiable en Anillo 2

## Rationale

_Explain why this task exists or the business driver behind it._

Abrir Datalevin tibio con actualizacion incremental por sello de blobs git y desacoplar session.cljc detras de un protocolo de motor del Anillo 2 para poder montar Postgres o Neo4j.

## Goal

_Describe the concrete result this task must produce._

Protocolo EngineStore (open!, watermark, apply-delta!, hydrate-db, capabilities, sync!, verify, reset!), esquema Datalevin sin perdidas con :source-file y retractacion por archivo, arranque tibio/incremental en session/plugins, mapeos estandar Direct Mapping/R2RML y RDF-star->LPG, y selector --engine.

## Scope

_State what is in scope and what is out of scope._

src/kimun/kernel/query/datalog.cljc, src/kimun/lib/session/engine.cljc, src/kimun/lib/session/engine_mappings.cljc, src/kimun/lib/session/session.cljc, src/kimun/ops/plugins.cljc, src/kimun/face/cli/main.cljc, src/kimun/face/cli/commands/sparql.cljc, test/kimun/lib/session/engine_test.cljc

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint && bb oracle && ./bin/kimun include check && ./bin/kimun pkg check && bb lean && bb test

## Done When

_Name the observable condition that makes the task complete._

Datalevin abre tibio con watermark sin re-leer archivos limpios, aplica deltas retractando archivos tocados, pasa verify-ring2-engine, y session.cljc usa EngineStore con --engine.
