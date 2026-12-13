# spec-export: the state diagram's initial is the top-level state

Task `task-spec-export-test-quitar-dependencia-del-binario-sldb-externo-o-corregir-initial-anidado`.
No commit.

## Evidence first

**The validator rule, in `SLDB_1/sldb` (read-only):**
`src/sldb/models/notation/diagram_specs/validator/validate_state.py:70-73` —

> `if d.data.initial in parent: raise ValidationError(f"Initial state '{d.data.initial}' is
> contained by '{parent[d.data.initial]}': each region has a single initial and the diagram
> initial must be a top-level state in {d.id}")`

and its docstring (`:48-53`) gives the reason: «El único inicial declarado es el del diagrama,
así que debe ser un estado de primer nivel; si estuviera contenido, su región tendría uno y la
de arriba quedaría sin el suyo.»

**Is that rule committed or only dirty?** Committed. `git -C SLDB_1/sldb status --porcelain`
on that file is **empty**, and the rule arrived in `9502ef15b` (2026-12-12, *"el tipo state
valida el árbol de contains, una inicial por región y el final alcanzable"*), with
`pyproject.toml:3` at `version = "0.1.16"` — the version the PATH binary reports.

**Kimun's export, before:** `state-data` (`src/kimun/lib/notation/spec_export.cljc:167`) set
`"initial" (first-root r ids lines focus)`, and `first-root` (`:154-161`) returns the focus
itself whenever it is a node — so a nested focus was exported as the initial, contradicting
the committed rule.

**Branch taken: fix the export** (not the env gate), because the rule is committed/released
behaviour and kimun's output was the thing out of contract.

## The fix

`src/kimun/lib/notation/spec_export.cljc`

- new private `top-level` (`:154-171`): walks the `contains` map from a state to its outermost
  ancestor, with a `seen` guard, and refuses to move when `kids` says nothing;
- `state-data` now emits `"initial" (top-level kids (first-root …))`.

Only `state-data` climbs: an activity spec's `"start"` is not a containment, so `first-root`
is untouched there and `component-data`/`class-data` are unchanged.

`test/kimun/lib/notation/spec_export_test.cljc`

- the exact-map expectation now has `"initial" "Machine"` for the fixture whose focus is
  `Machine.Running` inside `Machine`;
- a named assertion says why (committed rule, one initial per diagram, must be first level).

## Proof with the real binary (not the test's own word)

| YAML | `sldb notations validate` |
|---|---|
| exported now (`"initial": "Machine"`) | **exit 0** |
| same file with `"initial": "Machine_Running"` | **exit 1** — `[notations/spec-invalid] … Initial state 'Machine_Running' is contained by 'Machine': each region has a single initial and the diagram initial must be a top-level state in kimun-view` |

So the counterfactual the tester saw reproduces exactly, and the fix answers it.

## External-binary dependence

The test still asks `sldb notations validate` when `sldb` is on PATH and **skips with a warning
when it is not** (`sldb-validates!`, `spec_export_test.cljc:51-64`). With the export correct,
that validation now agrees with the committed rule instead of fighting it, so no env gate was
added: the suite does not *depend* on the binary (it skips), and when the binary is there it
checks something true.

## Validation (this environment, dirty `sldb 0.1.16-…-dirty` on PATH)

| check | result |
|---|---|
| `bb test kimun.lib.notation.spec-export-test` | **7 tests, 41 assertions, 0 failures, 0 errors** |
| `bb lint` | rings and docstrings ok: 164 files, 27 packages |
| `bb oracle` | 14 rows, 0 mismatches |

Log: `validation.log`.
