# `kimun.ops.stores` sin tests directos

Corte del 2026-12-14. `bb coverage` marcaba 19 namespaces sin cubrir; `kimun.ops.stores` solo se
probaba a través de la CLI (`stores seen|changed`), así que el análisis no lo veía.

## Hecho

- `test/kimun/ops/stores_test.cljc` (nuevo, 5 tests, 22 aserciones): `seen-dir` (`--store` >
  `KIMUN_STORE` > `<root>/.kimun`), `pointer`/`set-pointer!` (sin puntero, a HEAD, `:behind` tras
  un commit nuevo, `:previous`), `changed-data` (`:cli/usage` sin puntero ni `--since`; archivo
  cambiado con sus anclas; `.kimun` fuera), `safe-git-changed` (nil fuera de git, mapa dentro),
  `write-project-file!` (escribe, `:path/forbidden` en `..`/absoluta/`.git`, `:path/not-a-file`
  en directorio), `eval-ro`.

## Validación

- `bb test kimun.ops.stores-test` → 5 tests, 22 assertions, 0 failures, 0 errors.
- `bb test kimun.face.cli.changed-test kimun.face.cli.seen-test kimun.ops.stores-test`
  → 14 tests, 71 assertions, 0 failures, 0 errors.
- `bb coverage`: `ops` 19/23 → **20/23** (87.0%), `direct=10`; `kimun.ops.stores` ya no sale en
  «Uncovered namespaces».
- `bb lint` → 166 files ok, versions ok.
