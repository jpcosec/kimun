FILE:desk/tasks/task-tour-punta-a-punta-vivo-scripts-tour-mutation-sh-contra-superficies-actuales.md
---
sldb:
  by: agent
  at: '2026-12-13T08:32:43Z'
  authority: generated
  via: save_document_payload
id: task-tour-punta-a-punta-vivo-scripts-tour-mutation-sh-contra-superficies-actuales
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- scripts/tour_mutation.sh
- runs/subagents/2026-12-13-tour/transcript.txt
- f43f4d03b179f96086a0bde38b636548f9695ae9
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Tour punta a punta vivo: scripts/tour_mutation.sh contra superficies actuales

## Rationale

_Explain why this task exists or the business driver behind it._

Plan docs/v2/drafts/plan-producto.md:139 requires scripts/tour_mutation.sh rewritten each stage as living demo; file does not exist in repo today (only old transcript runs/subagents/2026-11-16-docs-al-dia-2/tour.txt). Current surfaces per README: declare read/add/anchors/terms/about/members, stores seen/changed/sense/health, fields get/set, declare generate. Published alpha.2 bundle verified by coordinator smoke (--version, declare read/about, stores ingest).

## Goal

_Describe the concrete result this task must produce._

scripts/tour_mutation.sh runs end-to-end on a fresh temp git project using a kimun binary (KIMUN_BIN env or repo bin/kimun): init spec+declarations, declare read, declare anchors before/after a committed edit (git-driven change detection), stores seen/changed/sense/health, declare about, declare add + read-back, fields get on a projection-linked doc if cheap, exit non-zero on any failed step with set -euo pipefail.

## Scope

_State what is in scope and what is out of scope._

IN: scripts/tour_mutation.sh only (+ evidence transcript under runs/subagents/2026-12-13-tour/). OUT: kimun src changes (STOP+report if a surface is broken), docs rewrites (README tour stays as-is).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Mirror README five-minute tour + monitoring commands exactly (bin/kimun equivalent =  default repo bin/kimun with KIMUN_POD passthrough). 2) Script creates mktemp project, traps cleanup unless KEEP=1, prints step banners. 3) Run it twice: with published alpha.2 bundle binary (/tmp/kimun-a2/... if present else HEAD bin/kimun) and record transcript; fix script (not src) until green. 4) bash -n + shellcheck if available.

## Validation

_List the checks required before this task can close._

- bash scripts/tour_mutation.sh

## Done When

_Name the observable condition that makes the task complete._

scripts/tour_mutation.sh exits 0 on a fresh temp project with the published alpha.2 binary and prints expected anchors changed->mutated flow + sense/health ok lines in transcript.

FILE:instruccion
Cold-bundle de la tarea task-tour-punta-a-punta-vivo-scripts-tour-mutation-sh-contra-superficies-actuales: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bash scripts/tour_mutation.sh

