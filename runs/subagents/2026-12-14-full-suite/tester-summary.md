# Full suite — 2026-12-14 (HEAD 0385f301 + dirty tree as-is)

Baseline (2026-12-12, pre graph/models): 802 tests, 7514 pass, 0 fail.

| step | exit | result |
|---|---|---|
| `bb lint` | 0 | `rings and docstrings ok: 166 files, 27 packages`; `versions ok: every manifest matches versions.edn` |
| `bb test` | 0 | `{:test 838, :pass 8076, :fail 0, :error 0, :namespaces 141}` |
| `bb oracle` | 0 | `14 rows, 0 mismatches` |
| `bin/kimun include check` | 0 | `ok: true`, every finding count 0 |

- Delta vs baseline: **+36 tests, +562 assertions, same 0 failures**, +12 namespaces (129 → 141).
- RAM guard `MemAvailable` read before each step: 9.0 GiB / 8.9 GiB / 5.0 GiB / 4.9 GiB (limit 3 GiB).
  One `bb` at a time under `/tmp/kimun-bb.lock`.
- No failures and no errors, so nothing to attribute to dirty files. For the record the tree is dirty
  with JP's work: 37 modified tracked files (e.g. `src/kimun/face/cli/commands/include.cljc`,
  `src/kimun/face/errors.cljc`, `src/kimun/lib/session/engine.cljc`, `src/kimun/ops/vocab.cljc`,
  `test/kimun/face/cli/vocab_test.cljc`, `test/kimun/ops/doctor_test.cljc`, `.github/workflows/*`,
  `python/kimun/*`, `docs/v2/*`) and 42 untracked entries. Tests and lint ran against that tree.
- Nothing committed, nothing edited outside this directory.
- Logs: `bb-lint.txt`, `bb-test.txt`, `bb-oracle.txt`, `include-check.txt`.
