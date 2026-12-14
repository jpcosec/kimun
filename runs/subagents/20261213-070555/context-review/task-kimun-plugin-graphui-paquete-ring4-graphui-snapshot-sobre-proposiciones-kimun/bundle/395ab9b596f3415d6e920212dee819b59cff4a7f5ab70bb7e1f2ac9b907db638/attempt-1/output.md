## REFORMULACION

**Propósito:** crear el repo nuevo `kimun-plugin-graphui` con dos paquetes: `graphui/onto` (Ring1: ontología `GraphData/UINode/UIEdge` y shapes espejo de deskops) y `graphui/cli` (Ring4: comando gobernado `graphui snapshot`), que emite un contrato propio `snapshot_version: 'kimun-graphui-1'` desde las proposiciones `declare` del proyecto host, omitiendo `position` si no hay layout.

**Resultado:** repo git con commit inicial, `kimun.lock.edn` listando ambos paquetes, README con contrato y nota de no compatibilidad con el productor sldb retirado, y evidencia E2E en `runs/subagents/2026-12-12-graphui-plugin/`.

**Repo:** `/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui`.

**Límites:** fuera SLDB_1 y el árbol de kimun; sin cambios en `kimun src` (STOP+report si se necesita kernel); sin React/UI ni features de posición/layout.

No es un agregado puro: es una tarea que produce dos paquetes. `onto` transfiere a `cli` el contrato/ontología; `cli` transfiere al host el JSON de snapshot; la validación conjunta es el E2E en host temporal.

## AMBIGUEDADES

1. "relations for node/edge fields": no define qué relaciones ni gramática de shapes; obligaría a inventar el esquema ontológico.
2. "the same SDK calls other governed cli packages use": no nombra API ni paquete de referencia; obligaría a inventar llamadas.
3. "fixture declaration project": no especifica contenido, predicados ni tamaño; obligaría a inventar el fixture.
4. "pinning onto+cli by relative lock path": sintaxis exacta del lock ambigua; obligaría a inventar el formato.
5. "when layout absent": no define cómo detectar ausencia de layout; obligaría a inventar la condición.
6. "metadata" de nodos/aristas: campos distintos de `node_type`/`relation_type` no enumerados; obligaría a inventar contenido.

## DRY-RUN

**Lecturas:** `kimun-plugin-surface` ui `pkg.edn`+`ui.clj`; deskops onto+cli `pkg.edn`; un `cli.clj` gobernado; `snapshot-output.json`; commit `7f1bb716...`.

**Cambios previstos:** crear repo; `packages/graphui/onto/{pkg.edn,src/graphui/onto.clj}`; `packages/graphui/cli/{pkg.edn,src/graphui/cli.clj}`; `kimun.lock.edn`; README; commit inicial.

**Dependencias:** binario HEAD de kimun, SDK/CLI gobernado, host temporal en `/tmp`, fixture de declaraciones.

**Validaciones futuras:** `kimun pkg check` en host temporal; `kimun graphui snapshot` sobre fixture; verificar nodos/aristas, `snapshot_version='kimun-graphui-1'` y ausencia de `position`.

## FUTURO

Otro nodo ejecutará el E2E y registrará evidencia; un humano decidirá ante un STOP por cambio de kernel y aprobará identidad/commit; un revisor comprobará contrato y no compatibilidad.
