# Tester validation — blocks pod-only (decision 11)

Task: `desk/tasks/task-un-solo-parser-de-markdown-en-blocks-borrar-parse-native-decision-11.md`
Independent run, no code edited. HEAD `71ba73f0`, working tree dirty (no commit).
Log: `tester-validation.log`.

## Verdict: PASS

| # | check | verdict | counts |
|---|---|---|---|
| 1 | `grep -rn parse-native src test docs/v2/04-superficie-markdown.md` | PASS | 0 matches (exit 1) |
| 2 | `flock … bb lint` | PASS | 162 files, 27 packages; versions ok |
| 3 | targeted `bb test` (blocks, anchors, selector-cst, capture, selector) | PASS | 26 tests, 182 assertions, 0 fail, 0 error, 5 ns |
| 4 | `flock … bb oracle` | PASS | 14 rows, 0 mismatches |
| 5 | `bin/kimun include check` | PASS | ok=true, all 6 findings 0, no warnings |

Mem guard: MemAvailable 6.3–6.6 GiB before each bb run; one bb at a time under
`flock /tmp/kimun-bb.lock`.

## Independent probes (not from executor evidence)

- `blocks/parse` with `ts/available?` false → `:markdown/parser-unavailable` + `:reason :pod-missing`.
- Pod returns unknown kind → same keyword, `:reason :unknown-block-kind`, `:kind "nope"`.
- Pod throws → original `ex-info` propagates (`pod boom`).
- Deleted helpers absent: `block-at quote-block para-end list-end list-type starts-block? table-at? hr-re delim-re` (all 0).
- Kept helpers present: `heading-re fence-re ordered-re bullet-re inline cells row blank? item-start list-items`.
- `parse` is `(parse-pod text)`, no `try`; ns + `parse`/`parse-pod` docstrings describe one reader; no `parse-native`/oracle claim remains.
- `docs/v2/04` §11.1 states decision 11 done, typed errors per reason, 13(a) tree-sitter wins.

## Notes

- Scope drift: `src/kimun/lib/models/selector.cljc` and `test/kimun/lib/models/selector_cst_test.cljc` changed but are not in the task's `files`/IN list. Change is behavior-neutral with pod present (block view only skipped for empty step lists); needed so a CST-only selector reaches `:docs/parser-unavailable`. Recorded, not blocking.
- Full `bb test` and an executor-vs-baseline test delta were not re-run (out of the assigned check list); targeted suite is green.
