# Tester validation — untrack-merge / `:retract` drop (2026-12-12)

Independent, no edits. Main checkout, HEAD `1c39fdb4 refactor(amend): drop the :retract mode of
diagram-amend-form` (parent `456b2a3b`). MemAvailable 2.6–4.9 GiB; bb runs serialized under
`flock /tmp/kimun-bb.lock`. Log: `tester-validation.log`.

## Verdict: PASS for the change; 1 pre-existing, real failure in `spec-export-test`

| # | check | result |
|---|---|---|
| 1 | `bb test authoring-structural-test declare-project-test` | PASS — 14 tests, 111 assertions, 0 fail, 0 error |
| 2 | `bb test kimun.lib.notation.spec-export-test` | **FAIL** — 7 tests, 39 pass, 1 fail, 0 error |
| 3 | `bb lint` | PASS — 164 files, 27 packages; versions ok |
| 4 | `bb oracle` | PASS — 14 rows, 0 mismatches |

### Failure detail (check 2)

```
FAIL in (state-spec-validates) (test/kimun/lib/notation/spec_export_test.cljc:75)
state: error: [notations/spec-invalid] /tmp/kimun-spec-export-…/state.yml: Initial state
'Machine_Running' is contained by 'Machine': each region has a single initial and the diagram
initial must be a top-level state in kimun-view
expected: (zero? (:exit r))  actual: (not (zero? 1))
```

Classification: **neither pod, venv nor SHACL/pyshacl**. The assertion shells out to the external
`sldb notations validate` (`/home/jp/anaconda3/bin/sldb`, `sldb 0.1.16 (v0.1.16-193-gb027f9ce4-dirty
at ~/proyectos/SLDB_1/sldb)`). So it is **real**: kimun's exported statechart YAML sets a nested
(`Machine.Running`) initial, which the current sldb validator rejects. Without `sldb` on PATH the
test only prints a skip warning, so the failure is binary-version dependent (environment-bound),
not this change's.

Not caused by `1c39fdb4`: the commit touches only `lib/declare/amend.cljc`, `ops/sdk.cljc`,
`ops/sdk/catalog.cljc`, `test/.../authoring_structural_test.cljc`. `spec_export.cljc` and
`spec_export_test.cljc` are untouched (`456b2a3b..HEAD` diff = those 4 files). Pre-existing.

### Change itself corroborated

- `retract-form` appears once in `src`+`test`: the negative assertion
  `(nil? (resolve 'kimun.lib.declare.amend/retract-form))` at `authoring_structural_test.cljc:143`.
- Remaining `:retract*` hits are unrelated (`rdf/reason` `:retract-by`, session `:retract-sources`).
- No `:retract` case left in `diagram-amend-form`/catalog.

## Notes

- Executor's "also fails on the main checkout" claim holds by construction (same code path, no
  related file changed); reproduced here on main at `1c39fdb4`.
- Full `bb test`, `release_test`, `bundle_repl_test` not re-run (out of assigned scope).
