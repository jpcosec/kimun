# La tabla de rutas de `serve` en `06` era de la superficie retirada

Corte del 2026-12-14. `docs/v2/06-superficies-y-cli.md §4` decía `src/kimun/surface/http/routes.cljc`
y listaba rutas que ya no existen (`/stores`, `/stores/check`, `/stores/links`, `/docs`,
`/document*`, `/sections`, `/find`, `/models*`, `/edges*`, `/corpus/rank`,
`/graph/{cycles,…}`, `/similar`), y no tenía las de hoy (`/detector/status|tick`, `/plugins`,
`/types/check`, `/db/summary|query`, `/api/*`, `/api/author/*`).

Se reemplazó por la tabla real de `src/kimun/face/http/routes.cljc` (25 rutas, método, ruta y
qué hace), se conservó la nota de pureza de `/stores/sense|health`, que `heartbeat` no tiene
ruta, y que `POST /docs/ingest` está retirada.

## Validación

- `check_serve_routes.py` + `diff.txt`: 25 rutas en el código, 25 en la tabla, sin faltantes ni
  sobrantes (exit 0). Compara `{:method :path}` de la tabla de rutas con las filas del
  documento.
- `lint.txt`: `bb lint`, 136 archivos, 27 paquetes, ok.
