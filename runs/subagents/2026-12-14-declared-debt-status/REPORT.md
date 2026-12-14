# Deuda declarada del camino nuevo: estado de sus seis puntos

Corte del 2026-12-14. Cierra la verificación de
`desk/tasks/task-declared-debt-of-the-new-path` (drawer): cada límite que los informes
declararon, cerrado o con la decisión de mantenerlo escrita. Sin cambios de código; la
evidencia es el estado de `main` (`5db078c1`) y las corridas enlazadas.

`items.txt` tiene las salidas literales.

| # | punto | estado | evidencia |
|---|---|---|---|
| 1 | hilo abandonado tras un timeout en `serve`/MCP | **se mantiene, declarado** | `src/kimun/lib/declare/declare.cljc` (`run-limited`: la JVM/Babashka no puede detener un hilo que no coopera; daemon de prioridad mínima) y `docs/v2/drafts/diseno-evaluar.md §12` |
| 2 | MCP nunca probado contra un cliente real | **se mantiene, declarado** (sin red) | `docs/v2/drafts/plan-producto.md`, fila 5 (límites); el protocolo sí tiene prueba de ida y vuelta por stdio en `test/kimun/face/cli/mcp_test.cljc` |
| 3 | `surface.http` y `surface.index.cache` requiriendo `cli` | **resuelto** | ningún `kimun.face.cli` en `face/*` (salvo `face/cli`), `lib/` ni `ops/`; `pending-crossings` vacío en `scripts/check_rings.clj` |
| 4 | ciclo oculto `http.views` → `cli.main` | **resuelto** | `src/kimun/face/http/views.cljc` no requiere `kimun.face.cli` |
| 5 | `routes-shared` muerto en `stores check` | **resuelto** | `grep` de `routes.shared` y de `routes-shared` en `src/`: sin coincidencias |
| 6 | medir `declare` en proyectos grandes | **hecho** | desk real: 2 491 rutas y **25 143 proposiciones leídas** en 0 errores (`runs/subagents/2026-12-14-compare-about-sldb-edges/counts.md`); comando completo de una vista: 21,5 s (`…-deskops-views-as-generate-recipes/generate-1.txt`); autoindexación: 136 archivos, 2 012 proposiciones leídas (`…-self-index-layers/self-index.txt`) |

Nota: los nombres `kimun.surface.*` de los informes de noviembre son los módulos de antes del
renombre a `kimun.face.*`/`kimun.lib.*`; la deuda que nombraban se comprueba en los nombres de
hoy.

Con esto, de la tarea quedan solo los dos límites que se deciden mantener (1 y 2), ambos
escritos en los documentos que los declaran.
