# T1a — `L1` Polylith `interface.*` check, `component-prefixes`, and `kimun/architecture.clj`

## What changed
- `scripts/check_rings.clj`:
  - Completed `component-prefixes` with all 17 `lib` components (`declare`, `session`, `models`, `links`, `analysis`, `notation`, `typing`, `views`, `markdown`, `clojure`, `code`, `yaml`, `languages`, `rdf`, `pkg`, `scxml`, `pdf`).
  - Added rule **L1** (`non-interface-require?` over `polylith-components`): cross-component requires must go through `kimun.<comp>.interface` or `kimun.<comp>.interface.*`.
- `kimun/architecture.clj`:
  - Updated `RingZeroNamespace` pattern from dead `^\(ns kimun\.kernel\.` to the 9 real kernel component prefixes.
  - Updated `ring-of` to classify all 17 migrated `lib` components as `lib.<name>` (0 namespaces falling into `module.other`).
- `test/kimun/lint_test.cljc`:
  - Updated line 103 to `kimun.ops.interface.plugins`.
  - Added `polylith-interface-encapsulation-is-enforced` (negative and positive cases).
- `test/kimun/architecture_self_index_test.cljc`:
  - Added assertions for 0 `module.other` and classification of `lib.declare`, `lib.models`, `lib.rdf`.

## Validation (`validation.txt`)
- `bb lint`: exit 0 (`rings and docstrings ok: 300 files, 27 packages`; `versions ok: every manifest matches versions.edn`)
- `bb oracle`: exit 0 (`14 rows, 0 mismatches`)
- `bin/kimun include check`: exit 0 (`ok: true`, all finding counts 0)
- `poly check`: exit 0 (pre-existing Warning 205 on test fixtures only)
- `bb test-python` (after retiring `tests/test_deskops_compare.py`): exit 0 (`Ran 4 tests in 0.021s — OK`)
- `bb test` (full suite): exit 0 (`{:test 1051, :pass 9777, :fail 0, :error 0, :namespaces 192}`, 566 s)
