# Polylith: sexto componente `notation`

Corte del 2026-12-14. Se migró `kimun.lib.notation` (3 archivos: `notation`,
`spec-export`, `spec-read`) a componente Polylith real.

## Hecho

- `components/notation/src/kimun/notation/{notation,spec_export,spec_read}.cljc`
  (antes en `src/kimun/lib/notation/`), ns `kimun.notation.*`.
- `components/notation/src/kimun/notation/interface.cljc`: interfaz que re-exporta la
  API de notaciones, dibujo y SpecIR (`read-notation`, `builtin`, `palette`,
  `notation`, `catalog`, `default-id`, `where-matches?`, `render-template`,
  `fragments`, `projection`, `resolve-view`, `spec-type`, `spec-id`, `node-ids`,
  `->yaml`, `view->spec`, `view->yaml`, `lost`, `export-check`, `project-spec`,
  `projection-descriptor`, `read-spec` y constantes).
- Llamadores actualizados a `kimun.notation.interface`: `ops/sdk/catalog.cljc`,
  `ops/sdk/graph.cljc` y `test/kimun/lib/pkg/contracts_test.cljc`.
- Tests movidos a `components/notation/test/kimun/notation/` (`notation_test.cljc`,
  `spec_export_test.cljc` con ns `kimun.notation.*-test`) e `interface_test.cljc`.
- `components/notation/deps.edn` y `resources/.keep`; paths en `bb.edn` (`:paths`,
  `bb jar`) y `deps.edn` (`:dev`/`:test`).
- `scripts/check_rings.clj` reconoce `kimun.notation.*` como `[:lib "notation"]`
  (mismos externos permitidos) y `scripts/check_coverage.clj` como `lib.notation`.

Nota: `spec_export/default-id` (definido en la implementación) no se expone en la
interfaz porque colisiona con `notation/default-id`; ningún llamador externo lo usa.

## Validación

- `poly check` → `OK`; `poly info`: 6 componentes (`clojure`, `links`, `notation`,
  `scxml`, `typing`, `yaml`), 6 interfaces, 1 proyecto.
- `bb lint` → `rings and docstrings ok: 172 files, 27 packages`, versions ok.
- `bb test` (5 namespaces) → **36 tests, 557 assertions, 0 failures, 0 errors**
  (`interface_test` 2/15 + resto 34/542).
- `bin/kimun include check` → `:ok true`; `bb jar` construye y `--jar … include check` → ok.
- `bb coverage` → **172/172 namespaces (100.0%)**, 1179/1179 vars públicos.
