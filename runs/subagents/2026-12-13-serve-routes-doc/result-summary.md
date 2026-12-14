# `docs/v2/06` §4: las rutas de `serve`, separadas en vivas y retiradas

No commit. Un documento (`docs/v2/06-superficies-y-cli.md`, sección 4). Servidor de prueba
(`serve --port 8794`) detenido después, confirmado down.

## Qué estaba mal

- citaba **`src/kimun/surface/http/routes.cljc`**, un módulo que ya no existe (es
  `src/kimun/face/http/routes.cljc` desde la reorganización por anillos);
- mezclaba rutas vivas con familias retiradas —`/stores/check`, `/stores/links`, `/docs`,
  `/document`, `/document/ir`, `/similar`, `/graph/{components,central,…}`, `/models/*`— sin
  decir cuáles contestan.

## Qué dice ahora

Tres bloques: **lectura** (`/health`, `/schema`, `/graph`, `/doctor`, `/lint`, `/ast`,
`/fields`, `/extract`, `/render`, `/stores/sense`, `/stores/health`, `/plugins`, `/types/check`,
`/detector/status`); **grafo** (`/api/graph` + los nueve `/api/graph/*`, con el parámetro que
pide cada uno y sus errores `serve/missing-parameter` 400 / `graph/missing` 404); **escritura y
agregadas** (`POST /save`, `/api/author/*`, `/api/eval`, `/db/query`, `/detector/tick`,
`/db/summary`, `/api/catalog`, `/api/types`, `/api/plugins`). Y una línea con lo **retirado**
que hoy da 404, incluido `POST /docs/ingest` por `SERVE-4`.

## Validación (con `curl`, no leyendo)

| comprobación | resultado |
|---|---|
| rutas vivas probadas | **24, todas 200** |
| rutas retiradas probadas | `/stores/check`, `/stores/links`, `/docs`, `/document`, `/similar`, `/graph/components` → **404** |
| rutas en `routes.cljc` | 35 entradas |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |
| `bb lint` | versions ok; rings and docstrings ok |

Log: `validation.log`.
