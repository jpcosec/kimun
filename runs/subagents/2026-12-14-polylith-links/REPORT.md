# Polylith: quinto componente `links`

Corte del 2026-12-14. Se migró `kimun.lib.links` (5 archivos: `core`, `parser`,
`recovery`, `resolver`, `composer`) a componente Polylith real.

## Hecho

- `components/links/src/kimun/links/{core,parser,recovery,resolver,composer}.cljc`
  (antes en `src/kimun/lib/links/`), ns `kimun.links.*`.
- `components/links/src/kimun/links/interface.cljc`: interfaz que re-exporta
  `link-pattern`, `inline-predicate-pattern`, `matches`, `parse-links`, `stem`,
  `source-order`, `resolve-target`, `resolve-link`, `recover-links` y
  `compose-document`.
- Llamadores actualizados a `kimun.links.interface`: `ops/sdk/corpus.cljc` y
  `ops/doctor.cljc`; el test movido `core_test.cljc` requiere solo la interfaz.
- Tests movidos a `components/links/test/kimun/links/` (`core_test.cljc`, ns
  `kimun.links.core-test`, e `interface_test.cljc` nuevo).
- `components/links/deps.edn` y `resources/.keep`; paths en `bb.edn` (`:paths`,
  `bb jar`) y `deps.edn` (`:dev`/`:test`).
- `scripts/check_rings.clj` reconoce `kimun.links.*` como `[:lib "links"]` y mantiene
  `#{"clojure."}`; `scripts/check_coverage.clj` lo cuenta como `lib.links`.

## Validación

- `poly check` → `OK`; `poly info`: 5 componentes (`clojure`, `links`, `scxml`,
  `typing`, `yaml`), 5 interfaces, 1 proyecto.
- `bb lint` → `rings and docstrings ok: 171 files, 27 packages`, versions ok.
- `bb test` (4 namespaces: `links.interface`, `links.core`, `ops.doctor`,
  `face.cli.main`) → **43 tests, 480 assertions, 0 failures, 0 errors**.
- `bin/kimun include check` → `:ok true`; `bb jar` construye y `--jar … include check` → ok.
- `bb coverage` → **171/171 namespaces (100.0%)**, 1152/1152 vars públicos.
