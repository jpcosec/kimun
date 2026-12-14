# `06 §mcp` y `05 §1`: las cifras decían 29 y 21 herramientas, hoy son 39

## Hecho

- `docs/v2/06-superficies-y-cli.md §mcp`: «la tabla nombra las **39** herramientas que
  `tools/list` anuncia hoy (medido el 2026-12-14: 39; el 2026-12-13 eran 29)».
- `docs/v2/05-estado.md §1`: `face.mcp` (39 herramientas sobre stdio); 20 vocabularios compilados
  en `resources/kimun/vocab/` (más `scxml`, declarado a mano) — `vocab check` da 20 `checked`.
- `test/kimun/face/cli/mcp_test.cljc`: el test que compara tabla ↔ `mcp/tools` comprueba también
  que el número que afirma `06 §mcp` es `(count mcp/tools)`.

## Validación

- `printf 'tools/list' | bin/kimun mcp` → **39** herramientas.
- `bin/kimun --format json vocab check` → `checked: 20`, 20 prefijos (`dc … vcard`).
- `bb test kimun.face.cli.mcp-test` → 8 tests, 506 assertions, 0 failures, 0 errors.
- `bb lint` → 166 files ok, versions ok.
