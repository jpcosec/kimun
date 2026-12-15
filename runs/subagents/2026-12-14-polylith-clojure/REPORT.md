# Polylith: tercer componente `clojure`

Corte del 2026-12-14. Se migró `kimun.lib.clojure` (1 archivo de implementación, 5 llamadores)
a componente Polylith real.

## Hecho

- `components/clojure/src/kimun/clojure/anchors.cljc` (antes
  `src/kimun/lib/clojure/anchors.cljc`), ns `kimun.clojure.anchors`.
- `components/clojure/src/kimun/clojure/interface.cljc`: interfaz que re-exporta
  `element-selector`, `selector`, `elements`, `matching-elements`, `code-outline`,
  `definitions`, `matching`, `resolve`, `read-locator` y `language`.
- Llamadores actualizados a `kimun.clojure.interface`: `lib/languages.cljc`,
  `lib/languages/doc.cljc`, `lib/declare/generate.cljc`, `lib/declare/authoring.cljc`,
  `lib/typing/typing.cljc` y el test movido.
- Tests movidos a `components/clojure/test/kimun/clojure/` (`anchors_test.cljc` con ns
  `kimun.clojure.anchors-test` e `interface_test.cljc` nuevo).
- `components/clojure/deps.edn` y `resources/.keep`; `bb.edn` (`:paths`, `bb jar`) y
  `deps.edn` (`:dev`/`:test`) suman el componente.
- `scripts/check_rings.clj` reconoce `kimun.clojure.*` como `[:lib "clojure"]` y mantiene
  `#{"clojure."}`; `scripts/check_coverage.clj` lo cuenta como `lib.clojure`.
- Referencias de docs actualizadas (`03`, `06`, `17`, `05`).

## Validación

- `poly check` → `OK`; `poly info`: 3 componentes (`clojure`, `scxml`, `yaml`), 3 interfaces,
  1 proyecto.
- `bb lint` → `rings and docstrings ok: 169 files, 27 packages`, versions ok.
- `bb test kimun.clojure.interface-test kimun.clojure.anchors-test
  kimun.lib.declare.generate-test kimun.lib.typing.typing-test kimun.face.cli.main-test`
  → **43 tests, 618 assertions, 0 failures, 0 errors** (5 namespaces).
- `bin/kimun include check` → `:ok true`; `bb jar` construye y `--jar … include check` → ok.
- `bb coverage` → **169/169 namespaces (100.0%)**, 1137/1137 vars públicos.
