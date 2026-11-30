---
sldb:
  by: agent
  at: '2026-11-30T02:39:36Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-cortar-los-cruces-de-modulo-antes-de-mover.md
- desk/tasks/task-namespaces-por-modulo-y-regla-en-check-rings.md
# List of pill-xxx paths
pills: []
# List of ritual-xxx paths
rituals: []
# DAG phases: id, tasks, integration
phases: []
# e.g., system:sldb
tags: []
---

# sldb-refactor-worktree Board

## Purpose

_Explain what this board routes and why it exists._

Legacy board (`docs/v2/12 §1`: `desk/tasks/Board.md` is not editable by the CLI). It routes the
seven tasks promoted from the deskops drawer; keep it in sync by hand until the desk migrates to a
modeled artifact. The planning-era pills and rituals are in `docs/archive/desk/`.

## Notes

_Add short operational notes about the current routed set._

- External oracle for canonical-bytes [closed] - independent canonical-bytes oracle (`scripts/canon_oracle.py`, `bb oracle`).
- Rewrite the pre-v2 spec2viz specs [closed] - pre-v2 `target-*.yml` retired to `docs/archive/architecture/spec2viz/`.
- Contention test for heads commit! [active] - CAS retry and ConflictSet under concurrent writers (`kimun.kernel.heads`).
- ULID monotonicity and clock adapter [active] - time behind the Clock port in `kimun.kernel.ports`.
- Unreachable objects report and GC groundwork [active] - reshaped by the stable store (`docs/v2/12 §1` (Kernel y store, puntos 1 y 6)).
- Node host parity for the v2 kernel [active] - deferred by decision 14 (drawer/UI); `kimun.host.*` if retaken.
- Test coverage and lint tooling for Babashka [active] - lint done (`bb lint`); coverage and JVM run pending.

## Task Details

_Generated from the task references above._

- Cortar los cruces de modulo antes de mover [draft] - Los seis cruces de §1 no existen y authoring queda partido, sin mover ni renombrar archivos y sin cambiar el comportamiento de CLI, MCP, HTTP ni bridge.
- Namespaces por modulo y regla en check-rings [draft] - Cada namespace de src/ vive bajo el prefijo de su modulo segun §3 (kimun.kernel.{base, ports, graph, query, trees, anchoring, projection, support}, kimun.lib.*, kimun.legacy.*, kimun.ops.*, kimun.face.*) y scripts/check_rings.clj hace cumplir las reglas de dependencia de §3, con la deuda de legacy escrita como lista que solo puede achicarse.
