# Polylith: séptimo componente `code`

Corte del 2026-12-14. Se migró `kimun.lib.code` (3 archivos: `anchors`, `grammars`,
`cli`) a componente Polylith real.

## Hecho

- `components/code/src/kimun/code/{anchors,grammars,cli}.cljc` (antes en
  `src/kimun/lib/code/`), ns `kimun.code.*`.
- `components/code/src/kimun/code/interface.cljc`: interfaz que re-exporta las tablas de
  gramática (`python`, `javascript`, `typescript`, `tsx`, `sql`, `all`), `selector-keys`,
  `languages`, las funciones de anclaje (`node-text`, `span-lines`, `cleandoc`,
  `named-children`, `field-child`, `field-children`, `string-value`, `unwrap`, `parse`,
  `symbols`, `imports`, `module-docstring`, `elements`, `code-outline`, `top-level-blocks`,
  `extension`, `table-for`, `selector`, `matching-elements`, `read-locator`, `language`)
  y `commands` de `cli`.
- Llamadores actualizados a `kimun.code.interface`: `lib/markdown/tables`,
  `lib/languages`, `lib/languages/doc`, `lib/analysis/ast_compact`,
  `src/kimun/lib/declare/reading.cljc` (referencias) y `components/yaml/src/kimun/yaml/anchors.cljc`.
- Tests movidos a `components/code/test/kimun/code/` (`anchors_test.cljc`, `cli_test.cljc`
  con ns `kimun.code.*-test`) e `interface_test.cljc` nuevo.
- `components/code/deps.edn` y `resources/.keep`; paths en `bb.edn` (`:paths`, `bb jar`)
  y `deps.edn` (`:dev`/`:test`).
- `scripts/check_rings.clj` reconoce `kimun.code.*` como `[:lib "code"]` y mantiene
  `#{"clojure."}`; `scripts/check_coverage.clj` lo cuenta como `lib.code`.
- Docs actualizadas (`17-estandares.md`, `06-superficies-y-cli.md`).

## Validación

- `poly check` → `OK`; `poly info`: 7 componentes (`clojure`, `code`, `links`, `notation`,
  `scxml`, `typing`, `yaml`), 7 interfaces, 1 proyecto.
- `bb lint` → `rings and docstrings ok: 173 files, 27 packages`, versions ok.
- `bb test` (6 namespaces: code.interface/anchors/cli, analysis.ast-compact,
  anchoring.declared, face.cli.main) → **40 tests, 600 assertions, 0 failures, 0 errors**.
- `bin/kimun include check` → `:ok true`; `bb jar` construye y `--jar … include check` → ok.
- `bb coverage` → **173/173 namespaces (100.0%)**, 1209/1209 vars públicos.
