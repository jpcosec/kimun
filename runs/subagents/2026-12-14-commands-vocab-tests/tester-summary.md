# `kimun.face.cli.commands.vocab` sin tests directos

Corte del 2026-12-14. Otro de los namespaces que `bb coverage` marcaba sin cubrir: el grupo
`vocab` solo se probaba a través de la CLI.

## Hecho

- `test/kimun/face/cli/commands/vocab_test.cljc` (nuevo, 5 tests, 22 aserciones): `dispatch` con
  subcomando ausente/desconocido (`cli/usage`, exit 6, `:known`), `compile` pasa la respuesta de
  `ops.vocab/compile!` con sus argumentos, y las tres ramas de `check`: `:vocab/stale` (exit 2,
  `:stale`), `:vocab/roundtrip-mismatch` (exit 3, `:mismatches`) y el limpio con
  `{:checked :stale :mismatches :results}`. `ops.vocab` se sustituye con `with-redefs` en el borde.

## Validación

- `bb test kimun.face.cli.commands.vocab-test` → 5 tests, 22 assertions, 0 failures, 0 errors.
- `bb test vocab` → 3 namespaces, 11 tests, 72 assertions, 0 failures, 0 errors.
- `bb coverage`: `kimun.face.cli.commands.vocab` ya no sale en «Uncovered namespaces» (sigue
  `kimun.ops.vocab`).
- `bb lint` → 166 files ok, versions ok.
