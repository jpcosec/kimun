# Report: T4b — Extract `detector` brick from `ops`

- **Date:** 2026-12-19
- **Moved:** `detector.cljc` and `detector_rules_test.cljc` from `components/ops/` into `components/detector/` with flat `kimun.detector.interface` (`D2`).
- **Updated:** `bases/http/src/kimun/http/{core,routes}.cljc`, `bases/cli/src/kimun/cli/commands/stores.cljc`, `components/ops/src/kimun/ops/interface/plugins.cljc` (exposed `apply-incremental-files!`, `projection-post-db-fn`, `reading-assert-ops`), `bb.edn`, `deps.edn`, `projects/kimun/deps.edn`, `scripts/check_rings.clj`, `kimun/architecture.clj`.
- **Validation (`validation.txt`):**
  - `bb lint`: 317 files, 27 packages ok
  - `bb arch`: 317 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test` (targeted): 67 tests, 459 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
