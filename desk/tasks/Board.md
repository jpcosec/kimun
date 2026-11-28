---
sldb:
  by: agent
  at: '2026-11-28T22:04:09Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-sosten-minimo-certeza-y-consecuencia-de-un-cambio.md
- desk/tasks/task-cierre-de-pendientes-de-vistas-y-proyecciones.md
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

- Sosten minimo: certeza y consecuencia de un cambio [draft] - kimun calcula, sin guardar nada, la certeza de cada nodo que se apoya en anclas (firme: todos sus apoyos iguales; movido: alguno cambio o falta y otro sigue igual; suelto: ninguno sigue igual) y la consecuencia de un cambio (los nodos con camino desde un nodo cuyo apoyo cambio); toda vista trae la cuenta de su zona; re-anclar se declara con motivo; la web lo muestra.
- Cierre de pendientes de vistas y proyecciones [draft] - kimun view export comprueba la vuelta y la informa; render-view trae :looked y NotationView muestra el resumen Mire; graph-db usa la misma funcion de referencia canonica que declared-anchors (una sola implementacion); datalog/db->datoms proyecta :how y :by de las proposiciones; una e2e cubre el autor en el hover del documento.
