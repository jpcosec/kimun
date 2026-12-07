---
id: task-remates-residente-disco-v3-y-clases-edn
status: in_progress
summary: 'Remates de residente, compactación de disco Datalevin v3, declare remove, deduplicación de helpers en readers y benchmark de escala (~2.500 docs).'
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

- `bb lint` sin errores ni warnings.
- Tests focalizados de `resident-test`, `engine-test`, `doctor-test`, `declare-project-test` en verde.
- Benchmark `/dev/shm` ejecutado y tempdirs + residentes detenidos al finalizar.
