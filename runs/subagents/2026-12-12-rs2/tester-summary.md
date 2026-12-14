# Tester validation — RS2 surface contract doc (2026-12-12)

Task: `docs/v2/18-superficie-para-consumidores.md`. Independent, read-only; no `bb`.
MemAvailable 2.6 GiB. HEAD `01a7d6a8`.

## Verdict: FAIL — item 2 (invented CLI equivalents); items 1, 3, 4 pass

| # | check | verdict |
|---|---|---|
| 1 | 12 citations spot-checked | PASS 11/12 (1 mis-citation) |
| 2 | coverage of 5 consumers + gaps + no invented equivalents | **FAIL** |
| 3 | README authority table registers 18; 12 `RS2` done note | PASS |
| 4 | `include check` / `graph missing` | PASS |

### 1. Citations — 11 faithful, 1 mis-cited

Exact: `commands/pkg.cljc:15-26` (check-cmd) · `commands/direct.cljc:91,104,113`
(extract/render/validate-cmd) · `ops/models.cljc:56,66` (extract/render) · `cli/main.cljc:31,32,38,42`
(view/stores/serve/mcp) and `:26-49` (live group list) · `http/routes.cljc:268` `/health`,
`:269-270` `/stores/sense|health`, `:274-281` schema/graph/ast/fields/extract/render,
`:278,286` POST `/save`,`/db/query`, `:283-286` `/plugins`,`/types/check`,`/db/summary` ·
`face/mcp.cljc:40-115` (`kimun_*` with `:read-only true|false`) · `ops/envelope.cljc` exists ·
`face/errors.cljc:42-60` (exit codes: 0/1/2/3/4/5/6/7/70) · `face/cli/errors.cljc:8` (`exit-for`) ·
`commands/stores.cljc:201-210` (`ingest-v1`, read-only) · inventory
`runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md:25,29-33`
(527 total; deskops 330, pron 75, graph_ui 56, IR 37, spec2viz 29).

Mis-citation: `face/errors.cljc:62-68` is cited for «el `:message` es la frase que el consumidor
puede mostrar»; those lines are `cli-data` (strips `:type`, keeps reproducing ex-data for
`org.babashka/cli` errors). Range does not support the claim as written.

### 2. FAIL — invented equivalents (non-existent commands)

Sections exist for all five consumers (`§1` deskops, `§2` pron, `§3` graph_ui, `§4` specIR/
spec2viz) and 7 rows are explicitly marked «ninguna (gap)». But four rows claim CLI equivalents
that do not exist — and `§7` itself lists `find` and `graph` among the groups retired 2026-12-02:

| doc line | claimed | reality |
|---|---|---|
| `:38`, `:47`, `:49` | `kimun graph` | no `graph` group; `bin/kimun graph` → `exit 6` |
| `:46`, `:57` | `kimun find` | no `find` group; `bin/kimun find …` → `exit 6` |
| `:49` | `kimun include build --rebuild` | `include` has only `check`; probe → `exit 6` |

Live groups (`main.cljc:26-49`): repl, plugins, types, view, stores, declare, fields, sparql,
vocab, serve, resident, code, mcp, pkg, include, doctor, extract, render, validate. No `find`, no
`graph`. Affected rows also carry "alpha"/"gap" stability instead of a gap marker for the missing
verb.

### 3. PASS

- `docs/v2/README.md:77` registers `18-superficie-para-consumidores.md` with the RS2 scope.
- `12-ecosistema-y-pendientes.md:117` (`RS2`) ends with «**Hecho el 2026-12-12:** el contrato está
  escrito en `docs/v2/18-superficie-para-consumidores.md` …».

### 4. PASS

- `bin/kimun include check`: `ok: true`, all six findings 0, `warnings: []`.
- `deskops graph missing --root .`: `No missing graph references found.`

## Notes

- Doc headers/counts agree with the inventory (527/330/75/56/37/29).
- Gap marking is otherwise correct and gapped items are not dressed as equivalents.

---

# Re-verification after fix (Tester, no edits)

## Verdict: PASS — item 2 defect closed, citations corrected

1. **Probes** — `bin/kimun graph` → exit 6; `bin/kimun find x` → exit 6; `bin/kimun include build`
   → exit 6. All unknown-group usage errors, as documented.
2. **Rows now explicit gaps** — `:38` `.kg.json`: «no hay grupo `graph`» + nearest `kimun view
   export` / `kimun stores ingest --from-v1`; `:46` corpus: «no hay `kimun find`» + `declare
   terms/about/members`, `sparql`; `:47` `GraphSnapshot`: «no hay `kimun graph`» + `sparql`
   property paths, `view`; `:49`: neither `graph` nor `include build` exists (`include` only
   `check`/`gitignore`/`hook`, `include.cljc:132-136` — confirmed `:132-136` holds
   `{"check" "gitignore" "hook"}`); `:57`: «no hay `kimun find`» + `declare read`, `fields`. All
   five carry `**ninguna (gap)**`; no verb is claimed to exist outside a «no hay»/«no existe».
   Nearest equivalents verified real: `declare` subs `read anchors add remove terms about members
   generate preview` (`declare.cljc:87`), `sparql`, `view export`, `stores ingest --from-v1`.
3. **Corrected citations hold** — `face/errors.cljc:83-85` = `env/failure type (ex-message e)
   (cli-data …) (exit-for …)` (message is the exception text); `:66-69` = `cli-data` (ex-data
   minus `:type`); `ops/envelope.cljc:30-31` = `{:ok false` + `:error {:type :message :data}`.
4. **Tooling** — `bin/kimun include check`: `ok: true`, findings all 0, `warnings: []`;
   `deskops graph missing --root .`: `No missing graph references found.`

## Overall: PASS
