# Report: T4a — Extract `workspace-io` leaf brick from `ops`

- **Date:** 2026-12-19
- **Extracted:** `activity`, `author`, `edit`, `files`, `grep` (and their tests) from `components/ops/` into `components/workspace-io/`.
- **Added:**
  - `components/workspace-io/src/kimun/workspace_io/provider.cljc` (`make-workspace-io` implementing `kimun.ports.interface.contracts/WorkspaceIO`)
  - `components/workspace-io/src/kimun/workspace_io/interface/{activity,author,edit,files,grep,provider}.cljc`
  - `components/workspace-io/test/kimun/workspace_io/provider_test.cljc` (`check-workspace-io-contract`)
  - `components/projection/src/kimun/projection/interface/merge.cljc` (exposing `merge3` under Rule L1)
- **Updated:** 10 callers across `ops`, `cli`, and `http`; generalized `scripts/check_rings.clj` with `ops-components` and `ops-deps` DAG; updated `kimun/architecture.clj`, `bb.edn`, `deps.edn`, `projects/kimun/deps.edn`.
- **Validation (`validation.txt`):**
  - `bb lint`: 315 files, 27 packages ok
  - `bb arch`: 315 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test` (targeted): 46 tests, 411 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
