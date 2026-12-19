# Report: T9 — Polylith profile projects (`core`, `cli`, `http`, `mcp`, `kimun`) and `19-polylith.md`

- **Date:** 2026-12-19
- **Added:**
  - `projects/cli/deps.edn` (35/36 components; excludes `http`, `mcp`, `capabilities`)
  - `projects/http/deps.edn` (33/36 components; excludes `cli`, `mcp`, `capabilities`, `code-mode`, `doctor`)
  - `projects/mcp/deps.edn` (32/36 components; excludes `cli`, `http`, `code-mode`, `detector`, `doctor`, `errors`)
- **Existing:** `projects/core/deps.edn` (6/36 components: `anchoring`, `base`, `graph`, `ports`, `specir-core`, `trees`) and `projects/kimun/deps.edn` (full bundle).
- **Updated:** `docs/v2/19-polylith.md` (36 components, 3 bases, 5 projects + `development`, `brick.edn`, `D2`, rules `L1`–`L8`).
- **Validation (`validation.txt`):**
  - `poly check`: exit 0 across all 6 projects
  - `poly info`: verified profile matrix
  - Standalone `projects/core` smoke test: `:core-smoke-ok true :props 2`
  - `bb lint`: 321 files, 27 packages ok
  - `bb arch`: 321 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `bb test-python`: 4/4 OK
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
