FILE:desk/tasks/task-doc-truth-pass-06-nota-de-correccion-de-grupos-retirados-vs-cli-vivo.md
---
sldb:
  by: agent
  at: '2026-12-14T08:00:14Z'
  authority: generated
  via: save_document_payload
id: task-doc-truth-pass-06-nota-de-correccion-de-grupos-retirados-vs-cli-vivo
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
- runs/subagents/2026-12-13-doc06/tester-summary.md
- f2ac7b5d
depends_on: []
pills: []
files:
- docs/v2/06-superficies-y-cli.md
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Doc truth pass 06: nota de correccion de grupos retirados vs CLI vivo

## Rationale

_Explain why this task exists or the business driver behind it._

docs/v2/18 section 7 already flagged: docs/v2/06 section 3 describes retired groups (docs, models, find, edges, graph, semantic, corpus, sections, predicates, rebuild-indexes) removed 2026-12-02. Live groups per src/kimun/face/cli/main.cljc:26-49 and tester probes (bin/kimun graph/find/include build -> exit 6): repl, plugins, types, view, stores, declare, fields, sparql, vocab, serve, resident, code, mcp, pkg, include (check/gitignore/hook only), doctor, extract, render, validate, eval. Repo pattern for stale authority docs is dated correction notes (05-estado), not wholesale rewrite.

## Goal

_Describe the concrete result this task must produce._

docs/v2/06-superficies-y-cli.md gets a dated 2026-12-13 correction note at the top: body below is historical store-era contract; current live group list with per-group one-line purpose verified against bin/kimun --help/main.cljc; retired groups named explicitly as retired 2026-12-02. No body rewrite.

## Scope

_State what is in scope and what is out of scope._

IN: docs/v2/06-superficies-y-cli.md top note only + task file. OUT: body rewrite, code, other docs.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Probe ./bin/kimun --help (KIMUN_POD set) and read main.cljc:26-49 live groups. 2) Insert dated note after title/first blockquote in 05-estado style. 3) Tester probes retired verbs exit 6. Validation: bin/kimun include check; deskops graph missing.

## Validation

_List the checks required before this task can close._

- bin/kimun include check
- deskops graph missing --root .

## Done When

_Name the observable condition that makes the task complete._

06 top note lists live groups matching bin/kimun --help exactly and names retired groups as retired; no present-tense claim in the note asserts a retired verb exists.

FILE:instruccion
Cold-bundle de la tarea task-doc-truth-pass-06-nota-de-correccion-de-grupos-retirados-vs-cli-vivo: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bin/kimun include check
- deskops graph missing --root .

