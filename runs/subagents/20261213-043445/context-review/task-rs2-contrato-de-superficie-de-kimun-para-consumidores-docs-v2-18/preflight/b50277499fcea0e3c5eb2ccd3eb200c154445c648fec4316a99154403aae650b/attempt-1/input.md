FILE:desk/tasks/task-rs2-contrato-de-superficie-de-kimun-para-consumidores-docs-v2-18.md
---
sldb:
  by: agent
  at: '2026-12-13T04:34:45Z'
  authority: generated
  via: save_document_payload
id: task-rs2-contrato-de-superficie-de-kimun-para-consumidores-docs-v2-18
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/18-superficie-para-consumidores.md
- runs/subagents/2026-12-12-rs2/result-summary.md
- 7d4a098323b58859393d4223fa2c74aabef336ee
depends_on: []
pills: []
files:
- docs/v2/18-superficie-para-consumidores.md
- docs/v2/README.md
- docs/v2/12-ecosistema-y-pendientes.md
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# RS2: contrato de superficie de kimun para consumidores (docs/v2/18)

## Rationale

_Explain why this task exists or the business driver behind it._

Owner 2026-12-12 ratified semantic table and authorized finishing wrapper+consumers outside sldb repo. 12 RS1/RS2: RS2 is the surface contract (operations, types, errors, compat guarantees) written against real consumer usage; prerequisite inventory exists at runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md (deskops 330 sites, pron 75, graph_ui 56, specIR 37, spec2viz 29; most-referenced extract_model_data/render_model_markdown 75 refs). Kimun surfaces today: CLI groups incl. stores ingest --from-v1 (95ba6aa4), serve HTTP, MCP, pkg/plugin mount by kimun.lock.edn (ae7f8510, real deskops plugin E2E verified by coordinator).

## Goal

_Describe the concrete result this task must produce._

docs/v2/18-superficie-para-consumidores.md: the stable consumer contract — for each consumer usage in the inventory, the kimun equivalent (CLI command / HTTP route / MCP tool / plugin package / Python-wrapper entry), envelope+exit-code contract, error types, and explicit non-guarantees; registered in docs/v2/README.md authority table. Every mapping cites code (file:line) or the inventory section.

## Scope

_State what is in scope and what is out of scope._

IN: docs/v2/18-superficie-para-consumidores.md (new), docs/v2/README.md authority-table row, 12 RS2 row status note. OUT: Python wrapper implementation (next task), consumer code changes, D-G.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Read inventory + preparacion.md in runs/research/2026-11-15/reemplazo-sldb/. 2) Map each inventoried sldb entry point to kimun surface by grepping src (face/cli commands+specs, face/http routes, face/mcp, ops/ingest, lib/pkg resolver, packages/sldb/*). 3) Write 18 with tables: per consumer, per operation, kimun equivalent + stability class (estable/alpha/ninguna). 4) Register in README table; update 12 RS2 row to done. 5) Validation: bin/kimun include check; grep spot-checks by tester.

## Validation

_List the checks required before this task can close._

- bin/kimun include check
- deskops graph missing --root .

## Done When

_Name the observable condition that makes the task complete._

18 exists covering all 5 consumers' inventoried entry points with kimun equivalents or explicit gaps; README registers it; 12 RS2 row no longer says sin empezar.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-rs2-contrato-de-superficie-de-kimun-para-consumidores-docs-v2-18: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

