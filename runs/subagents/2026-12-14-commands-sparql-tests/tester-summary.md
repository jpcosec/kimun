# `kimun.face.cli.commands.sparql` sin tests directos

Corte del 2026-12-14. Namespace en «Uncovered namespaces» de `bb coverage`: el grupo `sparql`
solo se probaba a través de la CLI y de la sesión.

## Hecho

- `test/kimun/face/cli/commands/sparql_test.cljc` (nuevo, 4 tests, 14 aserciones) sobre un
  proyecto temporal con `kimun/app.clj`: `ASK` por tokens posicionales (envelope `sparql`,
  `:form :ask`, `:boolean true`, `:looked`), `-f FILE` lee la consulta y un archivo ausente es
  `:file/not-found`; `:cli/usage` para consulta vacía o ausente y `--limit 0`/`abc`;
  `--context "app, other"` y `--limit 5` se aceptan.

## Validación

- `bb test kimun.face.cli.commands.sparql-test` → 4 tests, 14 assertions, 0 failures, 0 errors.
- `bb coverage`: `face` 17/30 → **18/30** (60.0%), `direct=16`; `kimun.face.cli.commands.sparql`
  ya no sale en «Uncovered namespaces».
- `bb lint` → 166 files ok, versions ok.
