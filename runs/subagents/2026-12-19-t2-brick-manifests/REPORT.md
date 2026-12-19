# Report: T2 — `brick.edn` manifests, L2/L3/L4 gates, and D2 interface cleanup

- **Date:** 2026-12-19
- **D2 interface cleanup:**
  - Removed the 4 unused flat `interface.cljc` files from `code`, `links`, `notation`, and `typing`.
  - Updated their 4 `interface_test.cljc` files and added `check-mixed-interfaces` to `scripts/check_rings.clj`.
- **D1 manifests & shared reader:**
  - Added `components/pkg/src/kimun/pkg/{brick,interface/brick}.cljc` validated with `kimun.base.interface.schema`.
  - Generated 42 `brick.edn` manifests (`components/*`, `bases/*`, `pods/treesitter`, `adapters/{semantic,pdf,embeddings}`).
- **Static gates in `scripts/check_rings.clj`:**
  - **L2:** every component/base has a valid `brick.edn`, ring monotonicity holds, and golden parity matches `check_rings` tables.
  - **L3:** `check-ontology-terms` checks `:uses-terms` against `:provides` of required packages.
  - **L4:** forbids `:optional? false` Ring 0 core bricks from requiring `:optional? true` bricks.
- **Validation (`validation.txt`):**
  - `bb lint`: 316 files, 27 packages ok (L1–L6 + D2 active)
  - `bb test` (targeted): 6 namespaces, 22 tests, 258 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
