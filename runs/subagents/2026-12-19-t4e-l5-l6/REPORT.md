# Report: T4e — Per-brick LOC ratchet (L5) and `requiring-resolve` allowlist (L6)

- **Date:** 2026-12-19
- **Changes:**
  - `scripts/check_rings.clj`:
    - **Rule L5:** enforces default non-empty `src/` ceiling of `2500` LOC per Polylith component, with shrinking `brick-loc-baselines` for the 5 remaining bricks above 2500 (`declare 5250`, `models 3100`, `ops 4650`, `rdf 2850`, `session 2900`; `ops` dropped from 9,132 to 4,646 LOC). Flags stale baselines when a brick drops `<= 2500`.
    - **Rule L6:** restricts `(requiring-resolve ...)` call forms strictly to `requiring-resolve-allowlist` (`#{"kimun.cli.main" "kimun.mcp.mcp"}`).
  - `test/kimun/lint_test.cljc`: updated `cross-module-requiring-resolve-fails-lint` to verify Rule L6 rejection/allowlisting and updated the L1 fixture target to `kimun.runtime.plugins`.
- **Validation (`validation.txt`):**
  - `bb lint`: 318 files, 27 packages ok
  - `bb arch`: 318 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test` (targeted): 13 tests, 140 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
