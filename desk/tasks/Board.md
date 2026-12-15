---
sldb:
  by: agent
  at: '2026-12-15T13:38:15Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-residente-transparente-y-cache-por-archivo-la-cli-de-kimun-le-habla-a-una-sesion-viva-y-una-escritur.md
- desk/tasks/task-auditoria-de-codigos-de-salida-claves-muertas-y-errores-que-caen-a-70.md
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

Revisado contra el código el 2026-12-04 (kimun `4573e61a`).

- External oracle for canonical-bytes [closed] - `scripts/canon_oracle.py`, `bb oracle` en CI (`e4358a19`).
- Rewrite the pre-v2 spec2viz specs [closed] - `target-*.yml` en `docs/archive/architecture/spec2viz/` (`8aabeda4`).
- Contention test for heads commit! [obsolete] - `kimun.kernel.heads` se borró en `32f99400`. La escritura concurrente hoy es `save-many!` con lock cooperativo (`47fa55b8`).
- Unreachable objects report and GC groundwork [obsolete] - el inventario se sacó en `e1fccc5b` y el object store se retiró en `bc64debd` (`docs/v2/12`, K5).
- ULID monotonicity and clock adapter [superseded → drawer] - El dueño definió que ULID monotónico no es el identificador necesario; decisión archivada en `desk/drawer/tasks/task-ulid-descartado-retirar-puerto.md`.
- Node host parity for the v2 kernel [deferred] - postergado por la decisión 14; `kimun.host.*` hoy es `kernel.ports.*` (`183fc7e9`). No hay runner cljs.
- Test coverage and lint tooling for Babashka [open] - `bb lint` (`scripts/check_rings.clj`), `bb coverage` (`scripts/check_coverage.clj`), `bb test [filtro...]` y `bb oracle` en `ci.yml`. Solo falta ejecutar `:test` en JVM (`deps.edn`; requiere Clojure CLI además de Java).

## Task Details

_Generated from the task references above._

- Residente transparente y cache por archivo: la CLI de kimun le habla a una sesion viva y una escritura reevalua solo el archivo que cambio [closed] - (1) La CLI de kimun reenvia el comando a una sesion residente por proyecto (repl/sesion que ya existe) por un socket local, levantandola bajo demanda; (2) la lectura de cada archivo (.clj evaluado, fuente leida con tree-sitter) se guarda por hash de contenido y una escritura reevalua solo el archivo que cambio y lo que depende de el; (3) carga perezosa: cada comando carga solo sus namespaces.
