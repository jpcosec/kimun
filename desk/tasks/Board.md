---
sldb:
  by: agent
  at: '2026-11-30T05:06:12Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-sacar-del-kernel-lo-que-no-es-kernel.md
- desk/tasks/task-arboles-y-anclaje-genericos-lo-especifico-de-cada-lenguaje-sale-del-kernel.md
- desk/tasks/task-modulo-accion-del-kernel-primer-corte-con-hooks.md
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

- Sacar del kernel lo que no es kernel [draft] - kimun.kernel.base.envelope, kimun.kernel.ports.author, kimun.kernel.query.views, kimun.kernel.query.traversal, kimun.kernel.query.model y kimun.kernel.query.graph salen del kernel a sus destinos, sin cambiar comportamiento de CLI, MCP, HTTP ni bridge.
- Arboles y Anclaje genericos, lo especifico de cada lenguaje sale del kernel [draft] - kimun.kernel.trees solo tiene el contrato generico de un lenguaje (como se lee una fuente en partes con direccion y huella) y kimun.kernel.anchoring ancla, comprueba y re-ancla sobre cualquier lenguaje que reciba por argumento; Markdown y Clojure viven en librerias y se registran desde fuera del kernel, sin cambiar el comportamiento de declare anchors, la certeza de Sosten, CLI, MCP, HTTP ni bridge.
- Modulo Accion del kernel, primer corte con hooks [draft] - Existe kimun.kernel.action con hooks declarados en kimun/*.clj (def-hook), disparo a mano y antes de escribir, efectos calcular y rechazar, las cuatro compuertas y el registro del resultado como proposicion calculada; se expone como operacion del SDK y por las entradas que ya exponen ops.
