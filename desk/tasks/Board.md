---
sldb:
  by: agent
  at: '2026-11-25T05:20:16Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-finish-wip-leer-readers-by-class.md
- desk/tasks/task-open-owner-decisions-that-hold-work.md
- desk/tasks/task-integrar-demo-web-de-kimun.md
- desk/tasks/task-migrar-navegacion-web-a-react-y-xstate.md
- desk/tasks/task-integrar-react-flow-en-el-grafo.md
- desk/tasks/task-aplicar-astryx-y-mostrar-codigo.md
- desk/tasks/task-resolver-anclajes-estructurales-de-clojure.md
- desk/tasks/task-conectar-documento-y-anchorings-a-kimun.md
- desk/tasks/task-previsualizar-recetas-de-kimun.md
- desk/tasks/task-conectar-composiciones-con-procedencia-por-bloque.md
- desk/tasks/task-agregar-code-mode-de-solo-lectura-por-mcp.md
- desk/tasks/task-comparar-taskdoc-con-sldb.md
# List of pill-xxx paths
pills: []
# List of ritual-xxx paths
rituals: []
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

- Finish wip-leer readers by class [ready_for_testing] - Branch wip/leer is rebased on origin/main, its tests and the whole suite pass, the readers have been run over a copy of the real deskops desk with the numbers recorded, and main is fast-forwarded to it and pushed.
- Open owner decisions that hold work [draft] - Each of the four rows of docs/v2/drafts/preguntas-abiertas.md carries the owner's answer, verbatim and dated, at the start of its second cell, prefixed by **Respondida (dueño, YYYY-MM-DD):** as the answered rows of that table already do; a question he declines is prefixed by **Sin decidir (dueño, YYYY-MM-DD):**.
- Integrar demo web de Kimun [draft] - Integrar fb6dff6b en main.
- Migrar navegación web a React y XState [draft] - Migrar navegación web a React y XState
- Integrar React Flow en el grafo [draft] - Integrar React Flow en el grafo
- Aplicar Astryx y mostrar código [draft] - Aplicar Astryx y mostrar código
- Resolver anclajes estructurales de Clojure [draft] - Resolver anclajes estructurales de Clojure
- Conectar Documento y Anchorings a Kimun [draft] - Conectar Documento y Anchorings a Kimun
- Previsualizar recetas de Kimun [draft] - Previsualizar recetas de Kimun
- Conectar Composiciones con procedencia por bloque [draft] - Conectar Composiciones con procedencia por bloque
- Agregar Code Mode de solo lectura por MCP [draft] - Agregar Code Mode de solo lectura por MCP
- Comparar TaskDoc con SLDB [draft] - Comparar TaskDoc con SLDB
