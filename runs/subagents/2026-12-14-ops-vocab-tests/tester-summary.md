# `kimun.ops.vocab` sin tests directos

Corte del 2026-12-14. Último namespace de `ops` en «Uncovered namespaces» de `bb coverage`.

## Hecho

- `test/kimun/ops/vocab_test.cljc` (nuevo, 4 tests, 22 aserciones) sobre proyecto temporal con
  `resources/kimun/vocab/sources.edn` (`:demo` compilado, `:hand` declarado a mano) y un Turtle
  mínimo: `compile!` responde `{:prefix :ns :iri :source :out :relations :lost-summary}` y escribe
  `resources/kimun/vocab/demo.clj`; `check-all` lo ve `:ok`, sin `stale` ni `mismatches`; editar
  la fuente lo deja `:stale`; entradas malas: `:vocab/missing` (fuente ausente, sin vocabularios,
  `.clj` no registrado en el manifiesto), `:cli/usage` (sin `--prefix`, `--rdf-format json`),
  `:vocab/declared` (compilar o comprobar un vocabulario `:declared true`).

## Validación

- `bb test kimun.ops.vocab-test` → 4 tests, 22 assertions, 0 failures, 0 errors.
- `bb coverage`: `ops` 20/23 → **21/23** (91.3%), `direct=11`; `kimun.ops.vocab` ya no sale en
  «Uncovered namespaces».
- `bb lint` → 166 files ok, versions ok.
