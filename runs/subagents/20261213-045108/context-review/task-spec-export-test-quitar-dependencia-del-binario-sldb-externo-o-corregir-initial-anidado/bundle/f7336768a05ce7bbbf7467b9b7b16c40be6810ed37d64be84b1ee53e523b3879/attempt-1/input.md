FILE:desk/tasks/task-spec-export-test-quitar-dependencia-del-binario-sldb-externo-o-corregir-initial-anidado.md
---
sldb:
  by: agent
  at: '2026-12-13T04:50:58Z'
  authority: generated
  via: save_document_payload
id: task-spec-export-test-quitar-dependencia-del-binario-sldb-externo-o-corregir-initial-anidado
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- test/kimun/lib/notation/spec_export_test.cljc
- runs/subagents/2026-12-12-spec-export/result-summary.md
- d3f7b1fb96a2353f66126f1412ab64cfc1bb8a45
depends_on: []
pills: []
files: []
pointers: []
task_type: task.debug
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# spec_export_test: quitar dependencia del binario sldb externo o corregir initial anidado

## Rationale

_Explain why this task exists or the business driver behind it._

Full suite in the untrack worktree exposed: kimun.lib.notation.spec-export-test state-spec-validates FAILS in this environment (1 fail) because it shells out to external 'sldb notations validate' (/home/jp/anaconda3/bin/sldb 0.1.16-dirty from SLDB_1/sldb): exported statechart sets initial='Machine_Running' (nested in Machine) and validator requires top-level initial. Baseline suites run 2026-12-11/12 in main checkout were green when sldb binary skipped or older. Kimun tests must not depend on a dirty external binary; and if the validator rule is the specIR contract, kimun export is wrong.

## Goal

_Describe the concrete result this task must produce._

spec-export-test passes deterministically in this environment without depending on the dirty external sldb binary: either kimun export emits a contract-valid initial (top-level ancestor) with updated expectations, or external validation is gated behind an explicit env opt-in with the skip documented in-test. Decision from evidence: read sldb notations validator rule (SLDB_1/sldb, read-only) and any spec in kimun docs for state initial semantics.

## Scope

_State what is in scope and what is out of scope._

IN: src/kimun/lib/notation/spec_export.cljc (only if export fix), test/kimun/lib/notation/spec_export_test.cljc. OUT: SLDB_1 anything (read-only reference), validator changes, other notation code.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Find validator rule in SLDB_1/sldb (notations validate: initial must be top-level) + its spec/docs; find kimun export initial computation (focus node). 2) Decide by evidence: if contract=top-level initial, fix export to emit top-level ancestor initial and update exact-map expectation; if contract allows nested and dirty binary is stricter than released, gate sldb-validates! behind env KIMUN_TEST_SLDB_VALIDATE=1 (default skip with warning, like no-sldb path). 3) Run targeted test in this env (dirty sldb on PATH) + bb lint + oracle.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.lib.notation.spec-export-test
- bb oracle

## Done When

_Name the observable condition that makes the task complete._

bb test kimun.lib.notation.spec-export-test green in this environment; no reliance on dirty external binary by default; rationale recorded in result summary.

FILE:instruccion
Cold-bundle de la tarea task-spec-export-test-quitar-dependencia-del-binario-sldb-externo-o-corregir-initial-anidado: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.lib.notation.spec-export-test
- bb oracle

