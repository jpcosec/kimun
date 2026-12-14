## REFORMULACION

Encargo: crear, desde cero, el repo `kimun-plugin-graphui` en `/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui`, con dos paquetes: `packages/graphui/onto` (ontología `GraphData/UINode/UIEdge` + shapes, espejo del onto de deskops) y `packages/graphui/cli` (Ring4, comando gobernado `graphui snapshot`). El comando debe leer las proposiciones `declare` del proyecto host y emitir JSON con `nodes[{id,label,node_type,metadata}]`, `edges[{source,target,relation_type,metadata}]` y `metadata:{snapshot_version:'kimun-graphui-1',snapshot_created_at}`. Incluye `kimun.lock.edn`, README con contrato y nota de no compatibilidad con el productor sldb retirado, commit inicial, y validación E2E en host temporal en `/tmp`. Límites: nada de SLDB_1, ni cambios en `kimun src` (STOP+reporte si hiciera falta tocar kernel), ni UI/React, ni posición/layout.

## AMBIGUEDADES

1. "the same SDK calls other governed cli packages use": no se nombra API ni paquete concreto; obligaría a inventar qué funciones del SDK usar para leer proposiciones y registrar el comando.
2. "mirroring deskops onto pkg.edn shape": no se adjunta el shape; obligaría a inferir campos/relaciones del onto desde cero.
3. "built from the host project's declare propositions": no define cómo localizar/consultar el grafo `declare` ni qué metadatos copiar; obligaría a inventar consultas y mapeos.
4. "metadata" de nodos/aristas: no se especifica contenido; obligaría a inventar claves.
5. "pinning onto+cli by relative lock path": formato exacto del lock y del host temporal no definido; obligaría a inventar layout de fixture.
6. "kimun pkg check (temp host)" y ejecución del comando: flags y binario "HEAD" no detallados; obligaría a inventar invocación.
7. "fixture declaration project": no se describe su contenido mínimo; obligaría a inventarlo.
8. "Ring1"/"Ring4": sin definición en el input; obligaría a asumir su semántica.
9. "initial commit by executor": sin mensaje, rama ni política de autoría; obligaría a inventarlos.
10. "non-compat with the retired sldb producer": redacción no fijada; obligaría a inventar el texto.

## DRY-RUN

Lecturas (solo lectura): `kimun-plugin-surface` ui `pkg.edn`/`ui.clj`; `kimun-plugin-deskops` onto+cli `pkg.edn`; un `cli.clj` gobernado de ejemplo; referencias del snapshot sldb. Cambios previstos: crear árbol del plugin, `pkg.edn` y `src/graphui/{onto,cli}.clj`, `kimun.lock.edn`, README, fixture temporal en `/tmp`. Dependencias: SDK de kimun para comandos gobernados, formato de lock, binario HEAD. Validaciones futuras: `pkg check` en host temporal, ejecución `graphui snapshot`, comprobación de `snapshot_version`, ausencia de `position` sin layout, revisión de JSON. Sin ejecutar nada.

## FUTURO

Otro nodo/humano debe resolver las ambigüedades (API SDK, shape onto, fixture), decidir si procede STOP por cambio de kernel, aceptar la evidencia en `runs/subagents/2026-12-12-graphui-plugin/`, y gestionar remoto/push del repo nuevo.
