FILE:desk/tasks/task-ingest-v1-kimun-lee-un-store-sldb-v1-sldb-sin-tocar-sldb.md
---
sldb:
  by: agent
  at: '2026-12-13T03:39:25Z'
  authority: generated
  via: save_document_payload
id: task-ingest-v1-kimun-lee-un-store-sldb-v1-sldb-sin-tocar-sldb
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- test/kimun/ops/ingest_test.cljc
- runs/subagents/2026-12-12-ingest-v1/result-summary.md
- 95ba6aa4bf347fb7658a9e43a59269e1a4f26250
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Ingest v1: kimun lee un store SLDB v1 (.sldb) sin tocar sldb

## Rationale

_Explain why this task exists or the business driver behind it._

Owner 2026-12-12: finish Python wrapper + consumers, outside the sldb repo. Scout verified kimun has NO v1 reader (grep migrate/from-v1 in src only unrelated descriptor.cljc): a v1 .sldb store (store.yaml + core/documents shards + index.sqlite, as in SLDB_1/deskops/.sldb) cannot be read by kimun at all, which blocks every consumer (deskops 520 sldb imports, specir 151, pron 92, graph_ui 142 in SLDB_1). RS1 row (12) explicitly: 'migrate --from-v1 se borro el 2026-11-15: hay que rehacer la migracion'. Owner approved RS1 criterion 2026-12-12; replacement inside sldb repo is out, this reader lives in kimun.

## Goal

_Describe the concrete result this task must produce._

A read-only v1 ingest in kimun (ops namespace + CLI command) that opens a v1 .sldb store and emits its documents/propositions as kimun statements/declarations data, reporting per-document losses explicitly (nothing silently dropped). Proven against a fixture v1 store in-repo and a read-only run against SLDB_1/deskops/.sldb from a temp copy (never writing back into SLDB_1), with counts compared against deskops doctor/list.

## Scope

_State what is in scope and what is out of scope._

IN: src/kimun/ops/ingest.cljc (new), new or existing CLI command namespace under src/kimun/face/cli/commands/ + specs.cljc registration, test/kimun/ops/ingest_test.cljc + minimal fixture store under test/fixtures/, docs/v2/10-escala.md:196 area note if fitting. Reading SLDB_1 code is reference only. OUT: writing v1, modifying SLDB_1 anything, Python wrapper (next task), plugin wiring, untrack-remove branch.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Read v1 format from SLDB_1 sldb store readers (reference only): store.yaml models/include, core/documents payload extraction (extract_model_data equivalent semantics), index.sqlite role (derived? when present). 2) Implement ingest: parse store.yaml, extract each document payload via existing kimun models machinery where possible, emit propositions/documents in kimun statement form already used by declare (see kimun.lib.declare). Loss report: any document/field not mappable goes to a :lost list with reason, never dropped silently, never abort on first loss. 3) CLI: kimun stores ingest --from-v1 PATH --format json (envelope contract like sibling commands; read-only, output to stdout/temp only). 4) Fixture: build smallest valid v1 store fixture by hand from v1 format (2-3 docs, one deliberately unmappable field) under test/fixtures/v1-store/. 5) Verify against real deskops store copied to temp dir under /tmp (or /dev/shm), compare document counts with deskops list/doctor output captured read-only.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.ops.ingest-test
- bb oracle
- bin/kimun include check

## Done When

_Name the observable condition that makes the task complete._

kimun stores ingest --from-v1 on the fixture and on a temp copy of SLDB_1/deskops/.sldb both succeed read-only; every input document is either emitted or listed in :lost with reason; counts match deskops own listing for the same store.

FILE:instruccion
Cold-bundle de la tarea task-ingest-v1-kimun-lee-un-store-sldb-v1-sldb-sin-tocar-sldb: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.ops.ingest-test
- bb oracle
- bin/kimun include check

