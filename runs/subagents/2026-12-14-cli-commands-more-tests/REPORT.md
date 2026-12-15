# Pruebas directas de los comandos restantes: cobertura 166/166

Corte del 2026-12-14. `bb coverage` listaba 7 namespaces de `face.cli` sin prueba directa;
se añadieron sus tests directos (sin tocar código de producción) y la auditoría queda al 100 %:

- `commands/models_test.cljc`: despacho y `cli/usage`, `models list` ordenado y con `--counts`
  (lee `projection-report`), `models show` declarado y `models/unknown` (exit 1).
- `commands/stores_test.cljc`: despacho de los seis subcomandos, `seen` lee/escribe puntero y
  valida argumentos, `changed` valida `--since`, veredictos de `health`
  (`needs-human`/`degraded`/`ok`), `ingest` exige `--from-v1`.
- `commands/direct_test.cljc`: `resolve-model` ( falta de modelo, `.edn` ausente), rechazo de
  posicionales extra y flags `--input`/`--data`/`--mode` obligatorias.
- `commands/code_test.cljc`: `code catalog` y `cli/usage` de despacho/aridad de `eval`.
- `resident_unit_test.cljc`: `resident dispatch` con cliente simulado: `status`/`stop` sin
  residente, argumentos posicionales y subcomando desconocido.
- `repl_test.cljc`: `repl dispatch` rechaza subcomandos desconocidos.
- `code_mode_worker_test.cljc`: `evaluate-payload` rechaza payload no-mapa y evalúa `(+ 1 2)`
  devolviendo el envelope `code eval` (sin lanzar subproceso).

## Validación

- `bb test` (los 7 namespaces nuevos) → **18 tests, 89 assertions, 0 failures, 0 errors**
  (`test.txt`).
- `bb coverage` → **166/166 namespaces (100.0%)**, 142 direct, 95 dedicated `*_test`,
  1106/1106 public vars, 164 test files (`coverage.txt`).
