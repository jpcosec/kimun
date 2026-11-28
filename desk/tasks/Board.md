---
sldb:
  by: agent
  at: '2026-11-28T08:58:30Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-cada-entrada-expone-una-operacion.md
- desk/tasks/task-autor-y-origen-de-cada-proposicion.md
- desk/tasks/task-editar-conserva-lo-ajeno.md
- desk/tasks/task-proyecciones-que-dicen-sus-reglas.md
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

- Cada entrada expone una operacion [draft] - Cada ruta de prototypes/kimun-web/bridge/server.py llama exactamente a una operacion del SDK (un nombre de sdk-catalog) con sus argumentos, sin (do ...) ni lecturas de disco propias; las escrituras sobre kimun/**/*.clj comprueban antes de escribir que el proyecto se sigue leyendo con el contenido nuevo y, si no, fallan con el error declare/* sin escribir.
- Autor y origen de cada proposicion [draft] - Toda proposicion del grafo lleva :how (:declared, :observed, :proposed o :calculated) y :by (string o nil); las que escriben las entradas llevan autor explicito; view-data, about, about-path, resolve-ref de prop: y la web lo muestran; lo derivado de nombres con puntos (parent, grupos, ancestros de relacion) viene marcado como calculado.
- Editar conserva lo ajeno [draft] - Con :expected-hash viejo y la version base que se vio, save-blocks!, write-file! y declare-add! fusionan en tres vias por lineas: si los cambios propios y ajenos no se solapan se escribe la fusion (conservando lo ajeno) y la respuesta lo dice; si se solapan falla con authoring/conflict y data con cada choque; la web muestra los choques.
- Proyecciones que dicen sus reglas [draft] - render-view, export-spec y preview devuelven una declaracion de proyeccion {:rules :conserves :check} y lo que se perdio medido; export-spec se comprueba volviendo (relee el YAML y compara nodos y relaciones con la vista); view-data dice en :looked que miro y por que una respuesta esta vacia; la web lo muestra.
