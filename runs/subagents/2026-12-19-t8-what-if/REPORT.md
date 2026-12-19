# Report: T8 — REPL `what-if` dry-run and guarded `accept-what-if!`

- **Date:** 2026-12-19
- **Added:**
  - `components/pkg/src/kimun/pkg/{what_if,interface/what_if}.cljc`: pure in-memory dry-run over immutable `graph.db` supporting `:propositions`, `:specir-forms`, and `:bridge` with optional `pySHACL` validation, returning `{:dry-run true :conforms :violations :lost :diff :db :candidate}`.
  - `components/capabilities/src/kimun/capabilities/interface.cljc`: exposed `what-if` and `accept-what-if!` (refuses non-conforming results with `:what-if/rejected`, persists conforming writes via `workspace-io/activity/record-write!`, unwrapping `(:activity res)` so `activity/revert!` undoes cleanly).
  - `components/capabilities/test/kimun/capabilities/what_if_test.cljc`: end-to-end test verifying zero git/disk mutation during `what-if`, rejection of invalid `specir.core` port type, acceptance of valid bridge with `:lost []`, and clean `revert!`.
- **Updated:** `components/capabilities/brick.edn` (`:requires ["workspace-io"]`), `scripts/check_rings.clj` (`ops-deps`).
- **Validation (`validation.txt`):**
  - `bb lint`: 321 files, 27 packages ok
  - `bb arch`: 321 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test kimun.capabilities`: 3 tests, 30 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
