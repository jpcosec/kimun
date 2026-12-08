---
id: task-remates-residente-disco-v3-y-clases-edn
status: ready_for_testing
summary: 'Implementados sync tras eval mutante, doctor --compact, declare remove, deduplicacion de helpers en deskops_readers y benchmark de escala sobre 2.500 docs.'
tags:
- workspace:desk
- artifact:task
- area:session
- area:cli
current_node: ''
history: []
references: []
depends_on:
- task-residente-transparente-y-cache-por-archivo-la-cli-de-kimun-le-habla-a-una-sesion-viva-y-una-escritur
pills: []
files:
- src/kimun/face/cli/resident.cljc
- src/kimun/lib/session/engine.cljc
- src/kimun/ops/doctor.cljc
- src/kimun/face/cli/commands/doctor.cljc
- src/kimun/face/cli/commands/declare.cljc
- src/kimun/face/cli/specs.cljc
- scripts/deskops_readers/
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Remates de residente, compactación v3, declare remove y escala en disco

## Rationale

Con el almacenamiento Datalevin v3 (datoms directos + 3 DBIs KV), `reading-cache` `v2.edn.gz` y las clases/mixins puras EDN ya aterrizados en la rama `residente`, quedan cuatro remates concretos del motor y la CLI más la verificación de escala real (~2.500 documentos) en disco.

## Goal

1. Sincronizar `:stat-sig`, limpiar `:declare-read-cache` y refrescar `:decl-graph` en el residente cuando `eval` modifica `kimun/**/*.clj`.
2. Exponer `kimun doctor --compact` delegando en `engine/compact-dir!` (rebuild atómico v3 + borrado seguro de DBIs legacy).
3. Implementar `kimun declare remove --to FILE 'FORM'` (local y residente) simétrico a `declare add` usando escritura atómica y chequeo en grafo.
4. Deduplicar helpers comunes (`ref-id`, `basename`, `vals-of`, `term`, etc.) en `scripts/deskops_readers/*.clj` importando desde `desk.base` si el mecanismo `::helpers` de `declare.cljc` lo soporta.
5. Medir el peso en disco y latencia con ~2.500 documentos sintéticos en `/dev/shm` usando clases EDN frente al layout previo.

## Validation

- `bb lint`: ok (144 files, 27 packages).
- `kimun.lib.session.engine-test`, `kimun.ops.doctor-test`, `kimun.face.cli.declare-project-test`, `kimun.face.cli.resident-test`, `kimun.deskops-readers-test`: pass (`0 failures, 0 errors`).
- Benchmark `/dev/shm` (2.500 docs Markdown sintéticos, 17.499 proposiciones, tempdirs eliminados y residente detenido):
  - `eval --datalevin` inicial: 33.310,6 ms; `data.mdb`: 8.294.400 B (~7,91 MiB).
  - Residente tibio `declare read`: 515,6 ms; `eval` consulta Datalog: 69,8 ms.
  - `doctor --compact`: `compacted? true`, `8.294.400 B -> 8.294.400 B`.
  - Compresión de instancias vía `kimun.lib.models.classes` (`compact-instance` vs `expand-instance` en 2.500 `Task`): 5.832 -> 19.999 triples (3,43x).
