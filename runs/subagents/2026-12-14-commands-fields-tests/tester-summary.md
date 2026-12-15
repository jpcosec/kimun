# `kimun.face.cli.commands.fields` sin tests directos

Corte del 2026-12-14. Namespace en «Uncovered namespaces» de `bb coverage`: el grupo `fields`
solo se probaba atravesando la CLI con una proyección real.

## Hecho

- `test/kimun/face/cli/commands/fields_test.cljc` (nuevo, 4 tests, 23 aserciones; sesión de
  proyecto y `ops.models` sustituidos en el borde con `with-redefs`): `dispatch` con subcomando
  desconocido/ausente (`cli/usage`, exit 6, `:known`); `get` por `DOC FIELD` y por la forma de un
  argumento `docs/…/field`; `:docs/missing` sin proyección ligada o sin archivo, `:fields/missing`
  campo que la proyección no lee, `:cli/usage` sin FIELD; `set` parsea YAML a datos con claves
  string (`{a: 1}` → `{"a" 1}`), pasa `(write-projection! rel {field val})` y responde `written`,
  `content-hash`; alias `show`/`create`/`update`.

## Validación

- `bb test kimun.face.cli.commands.fields-test` → 4 tests, 23 assertions, 0 failures, 0 errors.
- `bb test kimun.face.cli.fields-test kimun.face.cli.commands.fields-test` → 2 namespaces,
  6 tests, 47 assertions, 0 failures, 0 errors.
- `bb coverage`: `face` 18/30 → **21/30** (70.0%), `direct=19`; `kimun.face.cli.commands.fields`
  ya no sale en «Uncovered namespaces» (el salto incluye tandas de otros workers en el mismo árbol).
- `bb lint` → 166 files ok, versions ok.
