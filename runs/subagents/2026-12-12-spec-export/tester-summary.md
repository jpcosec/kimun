# Tester validation — spec-export nested initial fix (2026-12-12)

Independent, no edits. MemAvailable 4.4 GiB start, 4.0–4.4 GiB during bb. bb serialized under
`flock /tmp/kimun-bb.lock`. Working tree: `spec_export.cljc` + its test modified, no commit.

## Verdict: PASS

### 1. `bb test kimun.lib.notation.spec-export-test` — PASS

7 tests, 41 assertions, 0 failures, 0 errors (was 1 fail before: `state-spec-validates`).
Green with the dirty `sldb` 0.1.16 on PATH as default env — the external validator now accepts
the exported YAML.

### 2. Fix review — PASS, no infinite-loop risk

`top-level` (new, `spec_export.cljc:163-179`) climbs `kids` from the focus to the outermost
ancestor; `state-data` now exports `"initial" (top-level kids (first-root …))`.

- `(loop [cur sid seen #{}] …)` returns `sid` when `cur` is nil **or already in `seen`**, and
  `conj`s `cur` on every climb → the ancestor chain is finite, so the loop terminates.
- Empirical probes on the private fn (bb -e, `{"a" ["b"] "b" ["a"]}`, `{"a" ["a"]}`, leaf, chain):
  cycle → `a`, self-cycle → `a`, leaf `b` under `a` → `a`, chain `c⊂b⊂a` → `a`. All return, none hang.
- Degradation only: a cyclic containment (impossible in a drawn tree) falls back to the old
  contained initial instead of raising — invalid YAML, but bounded.
- Second-order note: if a node ever had two `contains` parents, `some` over the `kids` map would
  pick an arbitrary one (map order); containment is a tree in the drawn view, so not reachable today.

### 3. `bb lint` / `bb oracle` — PASS

- lint: 164 files, 27 packages; versions ok.
- oracle: 14 rows, 0 mismatches.

## Notes

- Test now asserts `"initial" "Machine"` (top-level ancestor of `Machine.Running`) and keeps the
  `sldb notations validate` call; skip-if-absent behaviour unchanged.
- Rule provenance (committed `validate_state.py`, sldb 0.1.16) is plausible and matches the error
  text I quoted in the earlier run; not re-read this pass.
