FILE:desk/tasks/task-montar-plugins-externos-en-kimun-por-kimun-lock-edn-con-rutas-relativas-onto-ring1-readers-ring3.md
---
sldb:
  by: agent
  at: '2026-12-13T04:28:03Z'
  authority: generated
  via: save_document_payload
id: task-montar-plugins-externos-en-kimun-por-kimun-lock-edn-con-rutas-relativas-onto-ring1-readers-ring3
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- test/kimun/lib/pkg/locked_plugins_test.cljc
- runs/subagents/2026-12-12-plugin-mount/result-summary.md
- ae7f8510d72adac16195225bca3b7ff2564fcc45
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Montar plugins externos en kimun por kimun.lock.edn con rutas relativas (onto Ring1 + readers Ring3)

## Rationale

_Explain why this task exists or the business driver behind it._

Owner vision 2026-12-12: everything sldb has should run as plugins mounted on kimun, with kimun logic and ring separation, outside sldb repo. Coordinator probe today: published bundle resolved an absolute-path lock pin to /home/jp/proyectos/kimun-plugins/kimun-plugin-deskops/packages/deskops/onto (ring 1, ok true, findings []). Unproven: portable RELATIVE lock paths escaping the host root (../), and Ring 3 readers / Ring 4 cli packages from an external locked repo loading in a live session. Resolver: src/kimun/lib/pkg/resolver.cljc discover-locked (fs/path root entry-path).

## Goal

_Describe the concrete result this task must produce._

A host project pins external plugin packages by relative path in kimun.lock.edn (../ sibling repos), pkg check resolves them, and a session loads a Ring 3 readers package from a locked external path so declare/read over desk artifacts works — all pinned by tests with in-repo fixtures (no dependency on sibling repos at test time).

## Scope

_State what is in scope and what is out of scope._

IN: src/kimun/lib/pkg/resolver.cljc (only if relative-escape paths fail), test fixture minimal fake plugin packages (onto Ring1 + readers Ring3 pkg.edn+entry clj) under test/fixtures/plugins/, test in test/kimun/lib/pkg/ (resolver or session level), docs/v2/13-include.md or pkg docs note if lock path semantics change. OUT: mounting real SLDB_1/deskops desk (next task), Python wrapper, changes in kimun-plugins repos, absolute-path behavior change.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Probe fs/path + normalize behavior for entry-path '../plugins-fake/onto' from a temp host root (resolver.cljc:95-140 read first). 2) If broken, minimal fix: resolve against root, absolutize+normalize for regular-file?, keep manifest-rel display absolute when outside root (already the fallback). 3) Fixture: test/fixtures/plugins/fakeonto/{pkg.edn,src/fake/onto.clj} Ring1 minimal ontology package in the same shape as kimun-plugin-deskops/packages/deskops/onto/pkg.edn, and fakereaders Ring3 with a (reading ...) extractor for a tiny markdown desk artifact. 4) Test: temp host dir (test creates under target/ or java.io tmp) with kimun.lock.edn pinning both by ../../-style relative path computed from fixture location, kimun/app.clj requiring fakeonto, assert pkg check ok + session declare read extracts the artifact via fakereaders. 5) Full validation.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.lib.pkg.resolver-test
- bb oracle
- bin/kimun include check

## Done When

_Name the observable condition that makes the task complete._

Relative-path locked external packages resolve (pkg check ok, origin :locked) and the Ring 3 reader loads in-session in tests; absolute-path behavior unchanged.

FILE:instruccion
Cold-bundle de la tarea task-montar-plugins-externos-en-kimun-por-kimun-lock-edn-con-rutas-relativas-onto-ring1-readers-ring3: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- bb lint
- bb test kimun.lib.pkg.resolver-test
- bb oracle
- bin/kimun include check

