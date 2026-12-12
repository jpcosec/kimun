# blocks pod-only: parse-native retired (decision 11)

Task: `desk/tasks/task-un-solo-parser-de-markdown-en-blocks-borrar-parse-native-decision-11.md`
Prep: `71ba73f0`. No commit made.

## Result

`kimun.lib.markdown.blocks/parse` has one reader: the tree-sitter pod. The
in-process parser and its differential oracle are gone, with the helpers and
regexes only that parser reached.

## Changed files

- `src/kimun/lib/markdown/blocks.cljc` — `parse-native`, `block-at`, `quote-block`,
  `para-end`, `list-end`, `list-type`, `starts-block?`, `table-at?`, `hr-re`,
  `delim-re` deleted (each grep-verified to have no pod-path caller). New private
  `unavailable!` raises `:markdown/parser-unavailable` with `:reason`
  `:pod-missing` (same pattern and message as `cst_ast.cljc:283-295`) or
  `:unknown-block-kind` (with `:kind`). `parse` is `(parse-pod text)`: no
  `try`, so a pod exception propagates unchanged. ns docstring no longer
  mentions a fallback or an oracle.
- `src/kimun/lib/models/selector.cljc` — `extract-blocks` does not read the block
  view for an empty step list (a selector served only by CST steps must reach
  the CST's own `:docs/parser-unavailable`, not the block layer's error).
- `test/kimun/lib/markdown/blocks_test.cljc` — new: both reasons, the kind in the
  detail, and that the pod's own exception propagates identically.
- `test/kimun/lib/markdown/anchors_test.cljc` — pod gate: `aligned-spans` and the
  block layer answer the same typed error instead of a second reading.
- `test/kimun/lib/models/selector_cst_test.cljc` — the assertion that a no-pod
  block view equals the pod's (the retired oracle) now asserts the typed error.
- `docs/v2/04-superficie-markdown.md` §11.1 — decision 11 complete, one reading,
  decision 13(a) tree-sitter wins.
- `desk/tasks/task-un-solo-parser-…-decision-11.md` — Scope/Implementation Path
  record the decisions above.

## Grep

`grep -rn parse-native src test docs/v2/04-superficie-markdown.md` → 0 matches.

## Validation (flock /tmp/kimun-bb.lock)

| check | result |
|---|---|
| `bb lint` | rings and docstrings ok: 162 files, 27 packages |
| targeted (`blocks-test`, `anchors-test`) | 9 tests, 74 assertions, 0 failures, 0 errors |
| `bb test` (full) | 789 tests, 7460 assertions, 0 failures, 0 errors, 134 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |
| `bin/kimun include check` | no warnings, all counts 0 |

Baseline was 785/7445/0/0: +4 tests, +15 assertions, same green.
Full log: `validation.log` in this directory.
