# Borrar ruido de paridad y `:routes-shared` muerto (`PRUEBAS-ALMACEN`)

Worktree `/tmp/kimun-ruido-paridad-wt` sobre `41f166b7` (`main`).

## Decisiones registradas en `docs/v2/drafts/preguntas-abiertas.md`
1. `PRUEBAS-ALMACEN`: respuesta textual del dueño (`2026-11-26`): «todo lo que vaya a implicar dejar ruido boralo, paridad incluido».
2. `GRAMATICA-CLJ`: confirmación explícita del dueño (`2026-11-26`): «que todo se lea igual».

## Ruido borrado (8 archivos, +29 / -132 líneas)
- `src/kimun/cli/commands/stores.cljc` (`check`): retirados `:routes-shared`, el warning muerto `routes/shared-path` y la rama `:shared` (ya ausente en `kimun.surface.docs/route-coverage`).
- `test/kimun/cli/routes_test.cljc`: actualizadas las tuplas esperadas de `stores check` y agregada aserción negativa `(not (contains? ... :routes-shared))`.
- `test/kimun/cli/graph_test.cljc`: eliminados los helpers y tests de paridad v1 `source-parity-of-a-clean-world` y `source-parity-declared-gaps`, conservando cobertura directa de `graph export --exclude-tag`.
- `docs/v2/06-superficies-y-cli.md`: retirada la referencia a `:routes-shared` en `stores check` y la sección de rutas.
- Docstrings limpiados de referencias muertas a paridad v1 o archivos eliminados (`cst-ast-parity-test`, `tests/api/test_graph_source_parity.py`): `src/kimun/surface/links.cljc`, `src/kimun/cli/commands/links.cljc`, `src/kimun/graph/store.cljc` y `src/kimun/surface/markdown/ast.cljc`.

## Evidencia en este directorio
- `lint.txt`: `rings and docstrings ok: 114 files`.
- `directed.txt`: 26 namespaces (`routes`, `stores`, `graph`, `links`, contratos `doc14`/`spec16`/`wittgenstein`/`lint`, etc.) → `196` tests, `3450` aserciones, `0` fallos, `0` errores.
- `bb-test.txt`: `tree-sitter pod: available` → `136` namespaces en `283 s`, `1119` tests, `10750` aserciones, `0` fallos, `0` errores.
- `oracle.txt`: `9 rows, 0 mismatches`.
- `include-check.txt`: `ok: true`, los 6 conteos de `findings` en `0`.
