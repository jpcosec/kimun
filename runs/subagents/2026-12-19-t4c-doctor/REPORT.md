# Report: T4c — Extract `doctor` brick from `ops`

- **Date:** 2026-12-19
- **Moved:** `doctor.cljc` and `doctor_test.cljc` from `components/ops/` into `components/doctor/` with flat `kimun.doctor.interface` (`D2`).
- **Added:** `components/ops/src/kimun/ops/interface/grammar.cljc` (`grammar-db`) and exposed `anchor-standing` in `components/ops/src/kimun/ops/interface/sdk.cljc`.
- **Updated:** `bases/cli/src/kimun/cli/commands/doctor.cljc`, `bases/cli/test/kimun/cli/commands/doctor_test.cljc`, `bb.edn`, `deps.edn`, `projects/kimun/deps.edn`, `scripts/check_rings.clj`, `kimun/architecture.clj`.
- **Validation (`validation.txt`):**
  - `bb lint`: 318 files, 27 packages ok
  - `bb arch`: 318 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test` (targeted): 16 tests, 77 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
