# `docs/v2/06`: la nota contaba mal los grupos, y ahora no cuenta

No commit. Un documento: `docs/v2/06-superficies-y-cli.md` (la nota del 2026-12-13 que escribí
antes en esta sesión).

## Qué estaba mal

La nota decía «los **grupos vivos** son los de `main.cljc:26-49` … `mcp` y `resident` —
**veinte**». Con `graph` en el árbol son **veintiuno**, y `graph` ya no es sólo `data`/`cycles`:

```
main.cljc: 21 (code declare doctor eval extract fields graph include mcp pkg plugins render
            repl resident serve sparql stores types validate view vocab)
graph.cljc: "data" "cycles" "edges-from" "edges-to" "node" "neighbors" "descendants"
            "find" "parent" "roots"
--help:     4 líneas de `graph`, no una
```

Un número en una nota fechada caduca a la semana siguiente. La nota ahora **no cuenta**: nombra
`graph` con sus subcomandos, dice por qué no da cifra («se escribió con veinte grupos y el día
que entró `graph` ya eran veintiuno») y deja la lista viva donde siempre estuvo — `main.cljc` y
`bin/kimun --help`.

## Lo que la nota sigue afirmando, comprobado ahora

- los once grupos retirados el 2026-12-02 siguen fuera: `docs`, `models`, `find`, `edges`,
  `semantic`, `corpus`, `sections`, `predicates`, `rebuild-indexes` e `include build` →
  **exit 6** cada uno;
- los vivos contestan por subcomando (`declare read`, `stores health`, `include check`,
  `types check`, `plugins list`, `resident status`, `mcp`, `repl`) → **exit 0**.

## Validación

| check | result |
|---|---|
| `main.cljc` `groups` | 21, incluye `graph` |
| `bin/kimun --help` | 4 líneas de `graph` (data/cycles, node/edges-*/neighbors/descendants, parent/roots, find) |
| grupos retirados (11) | exit 6 |
| grupos vivos con subcomando real | exit 0 |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |

Log: `validation.log`.
