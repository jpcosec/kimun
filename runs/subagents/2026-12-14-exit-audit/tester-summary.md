# Exit audit — tester pass (2026-12-14)

Tree: HEAD `f7057301`, dirty with JP's WIP. No edits outside this directory.
`MemAvailable` before the runs: 4.9 GiB (guard 3 GiB); one `bb` at a time under `/tmp/kimun-bb.lock`.

## 1. Tests — PASS

`flock bb test kimun.face.errors-exit-test kimun.face.cli.main-test` → exit 0,
`{:test 17, :pass 307, :fail 0, :error 0, :namespaces 2}` (2 s).
- `kimun.face.errors-exit-test`: 3 tests, 54 assertions, 0 failures, 0 errors.
- `kimun.face.cli.main-test`: 14 tests, 253 assertions, 0 failures, 0 errors.
Log: `bb-test-tester.txt`.

## 2. Audit script — PASS

`flock bb runs/subagents/2026-12-14-exit-audit/audit.clj` (its header says exactly that) →
`types: 211` · 1 → 17 · 3 → 156 · 4 → 8 · 5 → 16 · 6 → 2 · 7 → 8 · **70 → 4**.
- The four at 70 are the deliberate ones the task names: `action/failed`, `cli/unexpected`,
  `datalevin/missing-fn`, `detector/closed`.
- `== raised types in the retired namespaces == none` (edges, find, index, links, query, route,
  sections, store).
Log: `audit-tester.txt`.

### Spot-check of 3 family mappings against `src/kimun/face/errors.cljc`

| type | `exit-for` | where in `errors.cljc` |
|---|---|---|
| `:trees/bad-language` | 3 | `"trees" 3` (family line 63) |
| `:rdf/shape-error` | 7 | `"rdf" 7` (line 64) |
| `:write/conflict` | 4 | `"write" 4` (line 66) |

Two extra checks of explicit entries: `:path/not-a-file` → 7 (line 31), `:store/corrupt` → 5
(line 49).

## 3. Lint — PASS

`flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
`versions ok: every manifest matches versions.edn`. Log: `bb-lint-tester.txt`.
