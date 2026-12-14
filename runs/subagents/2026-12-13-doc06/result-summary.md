# docs/v2/06: dated correction note (retired groups vs the live CLI)

Task `task-doc-truth-pass-06-…`. No commit. One doc changed plus the task's `files:` list.

## What the note says (inserted before §1)

> **Nota 2026-12-13: el cuerpo de este documento es de la era del store.** The inventory that
> follows — groups `docs`, `models`, `find`, `edges`, `graph`, `semantic`, `corpus`,
> `sections`, `predicates`, `rebuild-indexes` and `include build`, plus the format-4
> `.kimun/` store of §2 — describes the surface **before 2026-12-02**: those groups and that
> store were retired then (`05-estado.md`, 2026-12-02 note). Only §1 (envelope, global
> options, exit codes) still holds as written.
>
> The **live groups** are those of `src/kimun/face/cli/main.cljc:26-49`, and `bin/kimun --help`
> lists them: `eval` (and the bare `'(...)'` form), `repl`, `plugins`, `types`, `pkg`,
> `doctor`, `vocab`, `sparql`, `view`, `stores`, `include`, `extract`, `render`, `validate`,
> `fields`, `declare`, `code`, `serve`, `mcp`, `resident` — twenty. For the consumer surface
> contract, `18-superficie-para-consumidores.md` governs; here the history stays.

Style follows `05-estado.md`'s dated notes: the body is not rewritten, the note says what is
historical and where the live truth is.

## Live groups: 20

`main.cljc:26-49` has exactly those 20 keys; `bin/kimun --help` prints them as the
"kernel & plugins" block (`eval` displayed as `'(...)' | eval`) plus the `groups:` block.

## Probe exits (`probes.log`, `cli-help.txt`)

Retired, all `exit 6` (`cli/usage`): `docs`, `models`, `find`, `edges`, `graph`, `semantic`,
`corpus`, `sections`, `predicates`, `rebuild-indexes`, `include build`.

Live, subcommand answering `exit 0`: `declare read`, `stores health`, `include check`,
`types check`, `plugins list`.

## Validation

| check | result |
|---|---|
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |

Files: `cli-help.txt` (the full `--help`, exit 0), `probes.log`.

## Micro-fix 2026-12-13 (top note de `06`, tras el tester)

Alcance: sólo la nota de cabecera (líneas ~14-30) de `docs/v2/06-superficies-y-cli.md`. Cuerpo,
tablas y la fila MCP (~595) intactos.

| arreglo | antes | después |
|---|---|---|
| 1. `models` | «pero `models list` y `models show NAME` … el resto del grupo es `cli/usage`» | el grupo despacha: `list`, `show`, `check`, `add-field` (`models check` exit 0); registro sigue `commands: []` → incoherencia **sólo de metadatos** |
| 2. `graph` | 10 subcomandos | + `export` |
| 3. conteo | «veinte grupos … ya eran veintiuno» | frase de conteo eliminada |

Validación: `KIMUN_POD=…/pod-kimun-treesitter ./bin/kimun include check` → `ok: true`, exit 0, los
seis contadores de findings a 0, `warnings: []`. `grep veintiuno` → sin coincidencias. Sin `bb`.
Sin commit.
