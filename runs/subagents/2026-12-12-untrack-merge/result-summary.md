# untrack-remove: land the `:retract` drop, drop the duplicate `declare remove`

Worktree `/home/jp/proyectos/kimun-wt-untrack`, branch **`untrack-merge`** (new, from
`origin/main`), final HEAD **`1c39fdb4`**. No push. Nothing written outside the worktree.

## Equivalence check (step 1)

- `f5971ce1` "declare remove takes the declaring form out of kimun/*.clj" adds
  `src/kimun/lib/declare/removal.cljc` (205 lines) + a `declare remove REF` verb with
  `prop:ID` / `rel:CTX/NAME` / `FILE.clj:LINE` selectors, wired through
  `face/cli/commands/declare.cljc` and `authoring/save-documents!`.
- Main's `declare remove` came in `6aab6ee9` as **`declare remove --to FILE 'FORM'`** in
  `src/kimun/ops/declare.cljc` (form-text matching, graph check, `:removed false` no-op).
- **Not equivalent by implementation, equivalent in outcome** (a `declare remove` verb exists
  and is tested in main). `removal.cljc` does **not** exist in main. Coordinator decision:
  history shape does not matter → `f5971ce1` was **dropped**, only `8e8e2683` landed.
- `8e8e2683` ":retract drop" is **not** in main: `origin/main:src/kimun/lib/declare/amend.cljc`
  still defines `retract-form`.

## What landed

`1c39fdb4 refactor(amend): drop the :retract mode of diagram-amend-form` on top of `456b2a3b`.

## Conflict resolutions

| file | resolution |
|---|---|
| `src/kimun/ops/sdk.cljc` | conflict was an import-block/doc split; took main (`--ours`) in full, then **removed the `:retract (amend/retract-form …)` case** of `diagram-amend-form` — main still had it and `retract-form` no longer exists, so keeping it would not compile. |
| `src/kimun/ops/sdk/catalog.cljc` | main moved the catalog out of `sdk.cljc`; the commit's doc edit was re-applied at its new home (line 440): no `:retract`, `:replaces` only. Wording adjusted to main's actual verb — the commit said `declare remove prop:ID`, main has `declare remove --to FILE 'FORM'`. |
| `src/kimun/lib/declare/amend.cljc` | auto-merged: `retract-form` removed, ns docstring rewritten (no retraction form; git keeps history). |
| `test/kimun/lib/declare/authoring_structural_test.cljc` | auto-merged: asserts `(nil? (resolve 'kimun.lib.declare.amend/retract-form))`. |

## Validation (this worktree)

Environment note: a fresh worktree has no pod binary and no `adapters/semantic/.venv`; both are
gitignored artifacts. Validation used `KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter`
(read-only) and a temporary symlink to the existing semantic venv (removed afterwards). Without
them the failures are `:markdown/parser-unavailable` and SHACL "conforms: true" (pyshacl absent).

| check | result |
|---|---|
| `bb lint` | rings and docstrings ok: 164 files, 27 packages |
| `bb test kimun.face.cli.declare-project-test kimun.lib.declare.authoring-structural-test` | 14 tests, 111 assertions, 0 failures, 0 errors |
| `bb oracle` | 14 rows, 0 mismatches |
| `bb test` (full) | 798 tests, 7453 pass, **4 fail, 1 error**, 135 namespaces |

The 5 non-passing are not this change:

- `test/kimun/lib/notation/spec_export_test.cljc` `state-spec-validates` — **also fails on the
  main checkout** (`bb test kimun.lib.notation.spec-export-test` → 1 fail there): pre-existing.
- `test/kimun/face/cli/release_test.cljc` (2) and `bundle_repl_test.cljc` (1 fail + 1 error) —
  need `bb jar`/bundle artifacts that a fresh worktree has not built (gitignored build output).

Baseline quoted by the coordinator was 789/7460; this worktree reports 798 tests because main
has grown namespaces since that baseline. Every declare/amend namespace is green.

## Follow-up (not done here)

The other worktree (`/home/jp/proyectos/kimun-wt-untrack` branch `untrack-remove`) still holds
`f5971ce1` (the `removal.cljc` implementation). It is not landed; if its selector-based
interface is wanted later, it needs a decision against main's `--to FILE 'FORM'` verb.
