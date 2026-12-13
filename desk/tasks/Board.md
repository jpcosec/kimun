---
sldb:
  by: agent
  at: '2026-12-13T07:00:59Z'
  authority: generated
  via: save_document_payload
# board-xxx
id: board-001
# Affected workspace or domain
scope: desk
# List of task-xxx paths
tasks:
- desk/tasks/task-residente-transparente-y-cache-por-archivo-la-cli-de-kimun-le-habla-a-una-sesion-viva-y-una-escritur.md
- desk/tasks/task-remates-residente-disco-v3-y-clases-edn.md
- desk/tasks/task-compiladores-neutros-anillo-1-y-renderizado-subgrafo.md
- desk/tasks/task-kimun-plugin-graphui-paquete-ring4-graphui-snapshot-sobre-proposiciones-kimun.md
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
- Remates de residente, compactación v3, declare remove y escala en disco [closed] - 1. Sincronizar `:stat-sig`, limpiar `:declare-read-cache` y refrescar `:decl-graph` en el residente cuando `eval` modifica `kimun/**/*.clj`.
2. Exponer `kimun doctor --compact` delegando en `engine/compact-dir!` (rebuild atómico v3 + borrado seguro de DBIs legacy).
3. Implementar `kimun declare remove --to FILE 'FORM'` (local y residente) simétrico a `declare add` usando escritura atómica y chequeo en grafo.
4. Deduplicar helpers comunes (`ref-id`, `basename`, `vals-of`, `term`, etc.) en `scripts/deskops_readers/*.clj` importando desde `desk.base` si el mecanismo `::helpers` de `declare.cljc` lo soporta.
5. Medir el peso en disco y latencia con ~2.500 documentos sintéticos en `/dev/shm` usando clases EDN frente al layout previo.
- Compiladores neutros en Ring 1 y renderizado de subgrafo [closed] - 1. Añadir en `kimun/packages/sldb/migrate/src/sldb/migrate.cljc` los compiladores deterministas neutros (`compile-store-yaml`, `compile-relations`, `compile-rules`), reportando en `:lost` todo constructo no mapeable sin abortar en silencio.
2. Añadir `project-subgraph->markdown` en `src/kimun/lib/models/classes.cljc` sobre datos puros de subgrafo/clases EDN.
3. Probar determinismo, evaluación real con `kimun.lib.declare.declare/read-project` y reporte de `:lost`.
- kimun-plugin-graphui: paquete Ring4 graphui snapshot sobre proposiciones kimun [draft] - New plugin repo kimun-plugin-graphui with packages/graphui/onto (Ring1: GraphData/UINode/UIEdge ontology+shapes mirroring deskops onto pkg.edn shape) and packages/graphui/cli (Ring4: governed command 'graphui snapshot' emitting {nodes:[{id,label,node_type,metadata}],edges:[{source,target,relation_type,metadata}],metadata:{snapshot_version:'kimun-graphui-1',snapshot_created_at:...}} built from the host project's declare propositions), plus README stating the contract and non-compat with the retired sldb producer.
