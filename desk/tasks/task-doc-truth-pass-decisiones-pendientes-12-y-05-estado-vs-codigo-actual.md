---
sldb:
  by: agent
  at: '2026-12-12T18:08:44Z'
  authority: generated
  via: create_document
id: task-doc-truth-pass-decisiones-pendientes-12-y-05-estado-vs-codigo-actual
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- docs/v2/drafts/decisiones-pendientes.md
- docs/v2/12-ecosistema-y-pendientes.md
- docs/v2/05-estado.md
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Doc truth pass: decisiones-pendientes, 12 y 05-estado vs codigo actual

## Rationale

_Explain why this task exists or the business driver behind it._

Scout 2026-12-12 verified against current code: (1) decisiones-pendientes.md deuda menor (lines 155-159) claims proposals live only in session and an unlocated locator is read by the first registered language — both false: proposals persist in kimun/contributions.edn (src/kimun/ops/sdk.cljc:59,890) and locator reading is order-independent via :reads-unaccepted (src/kimun/kernel/trees/language.cljc:97-108, src/kimun/lib/languages.cljc:7,21). Decision 11 also landed 2026-12-11 (40331019) but the file still lists it under 'depends on decisions above'. (2) docs/v2/12 Parser Markdown section says the default parser is still native — false since decision 11. (3) docs/v2/05-estado.md 2026-11-16 note says 'declare generate en curso / no existe generar desde las proposiciones' — generate landed in main (src/kimun/lib/declare/generate.cljc). (4) Decision 12 row: kimun.legacy no longer exists under src/.

## Goal

_Describe the concrete result this task must produce._

Authority docs state only verified current facts: remove/correct the false deuda menor claims, mark decision 11 done, correct the 12 Parser Markdown default claim, add a dated correction note to 05-estado for generate, in each file's existing correction style (dated notes, no wholesale history rewrite). Every corrected claim cites its file:line evidence.

## Scope

_State what is in scope and what is out of scope._

IN: docs/v2/drafts/decisiones-pendientes.md, docs/v2/12-ecosistema-y-pendientes.md, docs/v2/05-estado.md. OUT: code, decisions 1-10/12 substance (owner-open), G layer, any claim not grep-verified in this pass.

Coordinator decisions (2026-12-12), all three applied:

- B1 — correct only CURRENT claims. `decisiones-pendientes.md:159` (deuda menor bullets) carries the verified facts: proposals persist in `kimun/contributions.edn` (`src/kimun/ops/sdk.cljc:58-60`, `:890-892`); locator reading is order-independent via `:reads-unaccepted` (`src/kimun/kernel/trees/language.cljc:97-108`, `src/kimun/lib/languages.cljc:7-8,21`). Line 129 (the historical report of closed task B) STAYS untouched. Decision 11 marked done at the `:152` area (`40331019` landed, closed in `53a794fb`); decision 12 recorded as fact — `find src -path '*legacy*'` is empty — with its owner-open semantic substance kept untouched.
- B2 — `docs/v2/12:131-138` edited as the current-state «Deuda de diseño» inventory, not a dated row: the `parse-native` oracle clause, the `blocks-parity-test` parity claim and the `native` default are gone, replaced by the decision-11 fact (`blocks/parse` and `cst_ast` pod-only, no pod = `:markdown/parser-unavailable`, citing `blocks.cljc` and `cst_ast.cljc:283-295`), consistent with the pod-only sentence that stays.
- B3 — scope extended to every item of the «No existe todavía» list of `05-estado.md:12`: nodos de código, relaciones como nodos, varias clases por nodo, declaraciones que reemplazan al store, generar desde proposiciones, capa G. Each verified by grep and restated in a `2026-12-12` dated note in the file's existing style (generate landed; the rest still absent, each with its citation).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) decisiones-pendientes: both deuda menor bullets restated as verified facts with citations; decision 11 moved to done (`40331019`, `53a794fb`); decision 12 states the `src/` fact with its `find` evidence. 2) 12: the clause-level rewrite of the Parser Markdown bullet (decision 11 fact, no oracle, no `native` default). 3) 05-estado: per-item verified status of the «No existe todavía» list in a 2026-12-12 dated note, plus the «En curso» clause marked as of that date. 4) Grep-verify every removed phrase is gone and every new claim's citation exists.

## Validation

_List the checks required before this task can close._

- bin/kimun include check
- deskops graph missing --root .

## Done When

_Name the observable condition that makes the task complete._

grep finds none of: 'primero de la lista' (as current claim), 'solo en la sesión viva', 'default sigue siendo native', 'declare generate está en curso', 'parse-native queda como oráculo' in the three files; each replacement cites an existing file:line, and `find src -path '*legacy*'` is empty. Verified: the four greps return nothing in the three files.
