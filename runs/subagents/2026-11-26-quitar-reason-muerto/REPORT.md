# Retirar la exigencia obligatoria de `--reason` (`RAZON`, opción A)

Worktree `/tmp/kimun-sin-reason-wt` sobre `98810a9b` (`main`).

## Cambios aplicados
- `src/kimun/cli/commands/docs.cljc`: retiradas las 4 guardas que obligaban a pasar `--reason` con `cli/usage` (`docs reanchor`, `docs mark --from`, `docs mark --unit` y `docs unmark` sobre unidades de campo); `--reason` queda como opción voluntaria y sus docstrings reflejan el contrato opcional.
- `docs/v2/06-superficies-y-cli.md`: documentado `[--reason TEXT]` como opcional en la tabla y notas de `docs`.
- Pruebas actualizadas para comprobar que los comandos operan sin `--reason`:
  - `test/kimun/cli/reanchor_test.cljc`
  - `test/kimun/cli/marks_test.cljc`
  - `test/kimun/cli/nested_units_test.cljc`
  - `test/kimun/cli/range_marks_test.cljc`
  - `test/kimun/cli/unit_close_move_test.cljc`

## Evidencia en este directorio
- `lint.txt`: `rings and docstrings ok: 115 files`.
- `directed.txt`: 27 namespaces → `189` tests, `2624` aserciones, `0` fallos, `0` errores.
- `bb-test.txt`: `tree-sitter pod: available` → `137` namespaces en `280 s`, `1124` tests, `10792` aserciones, `0` fallos, `0` errores.
- `oracle.txt`: `9 rows, 0 mismatches`.
- `include-check.txt`: `ok: true`, los 6 conteos de `findings` en `0`.
