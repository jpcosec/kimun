# Polylith: cuarto componente `typing`

Corte del 2026-12-14. Se migró `kimun.lib.typing` (2 archivos: `typing` y `members`) a
componente Polylith real.

## Hecho

- `components/typing/src/kimun/typing/{typing,members}.cljc` (antes en
  `src/kimun/lib/typing/`), ns `kimun.typing.typing` y `kimun.typing.members`.
- `components/typing/src/kimun/typing/interface.cljc`: interfaz que re-exporta
  `isa-relations`, `resolve-texts`, `validate`, `concept-closure` y `members-under`.
- Llamadores actualizados a `kimun.typing.interface`: `ops/plugins`, `ops/sdk`,
  `ops/sdk/types`, `ops/sdk/graph`, `ops/doctor`, `lib/rdf/shapes` y
  `test/kimun/ops/graph_ops_test.cljc`.
- Test movido a `components/typing/test/kimun/typing/typing_test.cljc` (ns
  `kimun.typing.typing-test`) e `interface_test.cljc` nuevo.
- `components/typing/deps.edn` y `resources/.keep`; paths del componente en `bb.edn`
  (`:paths`, `bb jar`) y `deps.edn` (`:dev`/`:test`).
- `scripts/check_rings.clj` reconoce `kimun.typing.*` como `[:lib "typing"]` y mantiene
  `#{"clojure."}`; `scripts/check_coverage.clj` lo cuenta como `lib.typing`.
- Referencias de docs actualizadas (`17-estandares.md`).

## Validación

- `poly check` → `OK`; `poly info`: 4 componentes (`clojure`, `scxml`, `typing`, `yaml`),
  4 interfaces, 1 proyecto.
- `bb lint` → `rings and docstrings ok: 170 files, 27 packages`, versions ok.
- `bb test` (5 namespaces: `typing.interface`, `typing.typing`, `ops.graph-ops`,
  `ops.doctor`, `face.cli.main`) → **38 tests, 474 assertions, 0 failures, 0 errors**.
- `bin/kimun include check` → `:ok true`; `bb jar` construye y `--jar … include check` → ok.
- `bb coverage` → **170/170 namespaces (100.0%)**, 1142/1142 vars públicos.
