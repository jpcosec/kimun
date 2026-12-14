# Doc truth pass: decisiones-pendientes, 12, 05-estado vs current code

Task: `desk/tasks/task-doc-truth-pass-decisiones-pendientes-12-y-05-estado-vs-codigo-actual.md`
No commit. Only the 3 docs + the task file were touched.

## B1 — decisiones-pendientes.md

- `:152` area: decision 11 struck from "depends on decisions above" and marked **cumplida
  2026-12-11** (`40331019`, closed in `53a794fb`), with `blocks/parse`/`cst_ast` pod-only and
  `:markdown/parser-unavailable` (`src/kimun/lib/markdown/blocks.cljc`).
- Decision 12: `kimun.legacy` absent as fact (`find src -path '*legacy*'` → empty); the
  semantic substance stays owner-open.
- `:159` deuda menor replaced by the two verified facts:
  - proposals persist in `kimun/contributions.edn` (`src/kimun/ops/sdk.cljc:58-60`, writes at
    `:890-892`);
  - locator reading is order-independent: `:reads-unaccepted` + `check-all` allows at most one
    (`src/kimun/kernel/trees/language.cljc:97-108`), registry order changes no answer
    (`src/kimun/lib/languages.cljc:7-8`), `default` at `:21`.
- Line 129 (historical report, task B) untouched.

## B2 — docs/v2/12 lines 131-138

Clause-level rewrite of the Parser Markdown bullet in the current-state «Deuda de diseño»
inventory: `parse-native`/oracle clause, `blocks-parity-test` parity claim and the `native`
default removed; replaced with the decision-11 fact (pod-only readers, no pod =
`:markdown/parser-unavailable`, `blocks.cljc` + `cst_ast.cljc:283-295`), decisions 13/13a
stated, phase-3 byte-range work kept as non-parity debt. Existing pod-only sentence kept
consistent.

## B3 — docs/v2/05-estado.md «No existe todavía»

`2026-12-12` dated note in the file's style, per-item verified:

| item | status | evidence |
|---|---|---|
| generar desde las proposiciones | **existe** | `src/kimun/lib/declare/generate.cljc`; called at `ops/sdk.cljc:743,1138`, `ops/doctor.cljc:297`, `lib/declare/authoring.cljc:666` |
| nodos de código | absent | `src/kimun/lib/code/` = anchors only (`anchors.cljc`, `cli.cljc`, `grammars.cljc`) |
| relaciones como nodos | absent | registered as declarations `kernel/graph/db.cljc:108-140`; reified only in RDF `lib/rdf/turtle.cljc:25` |
| varias clases por nodo | absent | `:class` only in hook/doc specs `db.cljc:424,559` |
| declaraciones reemplazan al store | absent | store still feeds `stores changed\|seen` |
| capa G | absent | separate package (decision 43), not under `src/` |

The "En curso: declare generate" clause now reads "en curso en esa fecha" and points at the
correction.

## Grep before / after (the three files)

| pattern | before | after |
|---|---|---|
| `primero de la lista` (current claim) | 1 (current bullet) | 0 current (1 historical, line 129, by design) |
| `solo en la sesión viva` | 1 | 0 |
| `default sigue siendo native` | 1 | 0 |
| `declare generate está en curso` | 0 (same claim, other wording) | 0 |
| `parse-native queda como oráculo` | 1 | 0 |
| `blocks-parity` | 1 | 0 |

## Validation

- `bin/kimun include check`: `"warnings": []`, all counts 0.
- `deskops graph missing --root .`: `No missing graph references found.`
- `find src -path '*legacy*'`: empty.
