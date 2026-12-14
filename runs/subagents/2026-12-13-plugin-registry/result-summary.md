# Registro base de plugins: siete grupos retirados dejan de anunciarse

No commit. Un archivo: `src/kimun/ops/plugins.cljc` (−7 líneas).

## El defecto

El registro base listaba **22** plugins; **16** con `commands: []`, y **siete** de ellos eran
grupos retirados el 2026-12-02 (`docs`, `edges`, `predicates`, `find`, `corpus`, `sections`,
`semantic`). Consecuencias verificadas:

- `kimun plugins list` anunciaba siete superficies que no existen;
- `kimun docs` contestaba `cli/usage: missing subcommand for plugin docs; known:` (vacío) —
  el mensaje del despacho de *plugins* para algo que ya no es ni grupo ni plugin.

## El cambio

Fuera esas siete entradas; quedan las 15 que sí tienen grupo vivo con namespace propio
(`eval repl plugins types declare view stores fields include doctor code serve mcp`) más
`models` y `graph`, que conservan su entrada y ya tienen grupo.

## Verificado en proceso fresco (el residente del checkout sigue con el código viejo)

```
kimun plugins list            -> 15 plugins
kimun docs                    -> eval/not-available, exit 6
message: "the evaluator surface (kimun docs) is not a known group or governed plugin; known groups: …"
```

Mismo código de salida (6) que antes, pero el mensaje ahora dice la verdad: `docs` no es ni
grupo ni plugin. `commands: []` sigue siendo el estado de los quince restantes que tienen grupo
en `main.cljc`; eso no cambia.

## Nada más se movió

| check | result |
|---|---|
| `bb lint` | rings and docstrings ok: 166 files, 27 packages |
| `bb test` (completa) | **826 tests, 7833 assertions, 0 failures, 0 errors**, 140 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |
| MCP `tools/list` | 32 tools, igual que antes (la poda es del registro CLI) |

Log: `validation.log`.
