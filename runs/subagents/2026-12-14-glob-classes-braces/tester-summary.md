# globs: `[abc]`/`[a-z]` classes and `{a,b}` alternatives (2026-12-14)

Cierra el límite declarado en `docs/v2/drafts/plan-producto.md` («el glob solo admite `*`, `**` y `?`»).

## Hecho

- `src/kimun/lib/declare/include.cljc`: `glob->regex` acepta `[abc]`/`[a-z]`, negadas con `!`/`^`
  delante, y `{a,b}` con llaves anidadas; una clase nunca casa `/` (`(?!/)`); `[`/`{` sin cerrar o
  clase vacía quedan literales. Mismo glob para `kimun.include.edn`, `(files patrón)`,
  `declare about --path` y `declare members`.
- Tests: `include_test.cljc` (clases, negación, llaves, anidadas, sin cerrar) y
  `propositions_test.cljc` (`members` con `{,x/}` y `[a-c]`).
- Docs: `docs/v2/13-include.md` §Globs y `docs/v2/06` fila `declare about`.

## Validación

- `bb test kimun.lib.declare.include-test kimun.lib.declare.propositions-test` → 12 tests, 90
  assertions, 0 failures, 0 errors.
- `bb test declare include-test` → 23 namespaces, 141 tests, 1134 assertions, 0 failures, 0 errors.
- `bb lint` → 166 files, 27 packages ok; versions ok.
