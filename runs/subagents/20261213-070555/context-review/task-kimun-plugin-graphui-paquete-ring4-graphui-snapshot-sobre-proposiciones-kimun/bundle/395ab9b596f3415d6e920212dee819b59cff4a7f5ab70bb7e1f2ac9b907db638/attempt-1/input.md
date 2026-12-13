FILE:desk/tasks/task-kimun-plugin-graphui-paquete-ring4-graphui-snapshot-sobre-proposiciones-kimun.md
---
sldb:
  by: agent
  at: '2026-12-13T07:05:46Z'
  authority: generated
  via: save_document_payload
id: task-kimun-plugin-graphui-paquete-ring4-graphui-snapshot-sobre-proposiciones-kimun
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/subagents/2026-12-12-graphui-plugin/snapshot-output.json
- 7f1bb71643c77e3cc60568fe480bc4a763748e1c
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# kimun-plugin-graphui: paquete Ring4 graphui snapshot sobre proposiciones kimun

## Rationale

_Explain why this task exists or the business driver behind it._

Owner vision 2026-12-12: sldb features as plugins mounted on kimun. Scout verified graph_ui snapshot producer is sldb-side (SLDB_1/UIs/graph_ui/src/contracts/graph_data.py UINode/UIEdge, adapters/snapshot_adapter.py) and kimun-plugin-surface covers editor contract only. Coordinator decisions: plugin defines its OWN snapshot contract (snapshot_version 'kimun-graphui-1'), plugin-side field rename (node_type from type/class, relation_type from predicate), position OMITTED when no layout data (never fake 0,0,0), lives in /home/jp/proyectos/kimun-plugins/kimun-plugin-graphui (outside sldb repo, outside kimun repo tree).

## Goal

_Describe the concrete result this task must produce._

New plugin repo kimun-plugin-graphui with packages/graphui/onto (Ring1: GraphData/UINode/UIEdge ontology+shapes mirroring deskops onto pkg.edn shape) and packages/graphui/cli (Ring4: governed command 'graphui snapshot' emitting {nodes:[{id,label,node_type,metadata}],edges:[{source,target,relation_type,metadata}],metadata:{snapshot_version:'kimun-graphui-1',snapshot_created_at:...}} built from the host project's declare propositions), plus README stating the contract and non-compat with the retired sldb producer.

## Scope

_State what is in scope and what is out of scope._

IN: /home/jp/proyectos/kimun-plugins/kimun-plugin-graphui/** (new git repo, initial commit by executor), validation via temp host in /tmp pinning onto+cli by relative lock path and running the command with HEAD binary. OUT: SLDB_1 anything, kimun src changes (STOP+report if plugin needs a kernel change), React/UI code, position/layout features.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Read kimun-plugin-surface ui pkg.edn + ui.clj and kimun-plugin-deskops onto+cli pkg.edn shapes (read-only) and one governed cli.clj command implementation pattern. 2) Author onto pkg (pkg.edn + src/graphui/onto.clj with relations for node/edge fields) and cli pkg (pkg.edn ring4 provides graphui/snapshot + src/graphui/cli.clj implementing snapshot over host declare graph via the same SDK calls other governed cli packages use). 3) kimun.lock.edn in plugin repo root listing both packages (mirror deskops plugin). 4) README: contract, snapshot_version, position omitted rationale, non-compat note. 5) Validate temp host E2E and record evidence in kimun runs/subagents/2026-12-12-graphui-plugin/.

## Validation

_List the checks required before this task can close._

- kimun pkg check (temp host)
- kimun graphui snapshot (temp host fixture)

## Done When

_Name the observable condition that makes the task complete._

Temp host pins graphui onto+cli by relative path, pkg check ok, and 'kimun graphui snapshot' on a fixture declaration project emits JSON with nodes/edges from its propositions, metadata.snapshot_version='kimun-graphui-1', no position field when layout absent.

FILE:instruccion
Cold-bundle de la tarea task-kimun-plugin-graphui-paquete-ring4-graphui-snapshot-sobre-proposiciones-kimun: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- kimun pkg check (temp host)
- kimun graphui snapshot (temp host fixture)

