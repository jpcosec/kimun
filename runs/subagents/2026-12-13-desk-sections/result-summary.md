# Desk health: 3 doctor errors → 0, by writing the sections the model reads

Follows `2026-12-13-desk-doctor` (4 → 3, the `architecture` namespace). No commit.

## Why the three documents were unreadable

Not missing content — missing **sections in the template's order**. `TaskDoc`'s extractor
maps markers positionally, so a document with `Rationale` + `Goal` + `Validation` and no
`Scope`/`Implementation Path` reads its Validation bullets **into `scope`** and answers
`validation: []` (probed: `validation: []`, `scope: '…bb lint…'`). The drawer note had
`Done When` but no `Implementation Path` before it, so `done_when` came back `''`.

The fix is therefore additive: write the absent sections, in order, with their real content.

| document | added |
|---|---|
| `desk/tasks/task-compiladores-…md` | `## Scope` (the migrate package + `classes.cljc` and their tests), `## Implementation Path` (compile to EDN in `sldb.migrate`, project in `classes`, `:lost` never an exception), `## Done When` (deterministic, `:lost` names every unmappable construct, 17 tests/91 assertions green) |
| `desk/tasks/task-remates-…md` | `## Scope` (the resident and CLI files, `/dev/shm` measurement leaves nothing), `## Implementation Path` (sync after mutating `eval`, `doctor --compact` → `compact-dir!`, `declare remove` symmetric to `add`, dedup readers' helpers, measure ~2.500 docs), `## Done When` (resident reflects an edit without restart, `compacted? true`, `declare remove` fails instead of writing, one home for the helpers, benchmark numbers) |
| `desk/drawer/tasks/task-ulid-…md` | `## Implementation Path` ("Ninguna: la nota no toca código…") |

No frontmatter was touched; no content was removed. `+31/−1` across three task documents
(the `−1` is `Board.md`'s generated timestamp + the new task line).

## Validation

| check | before | after |
|---|---|---|
| `deskops doctor --root .` errors | **3** | **0** (exit 0) |
| `deskops list tasks --root .` | exit 0 | exit 0 |
| `deskops graph missing --root .` | ok | `No missing graph references found.` |
| `bin/kimun include check` | ok | `"warnings": []` |

Alerts after: 2 — the pre-existing `task-residente` one and, newly visible,
`task-remates: 1 block(s) its model does not read would be lost on a rewrite`. It was an
*error* before, so it could not be reported as an alert; the block is the nested bullet list
under `## Validation` (a benchmark's indented sub-points), which the renderer flattens into a
single line. Nothing is erased today, and flattening those bullets would rewrite the
document's history, so the alert stays.

## Diff

`git diff --stat desk/` → 3 task files (+12/+12/+4) plus `Board.md`'s generated timestamp.
