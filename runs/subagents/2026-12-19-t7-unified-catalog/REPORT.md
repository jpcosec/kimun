# Report: T7 — Unified `CapabilityProvider` catalog (MCP + Code Mode + SDK)

- **Date:** 2026-12-19
- **Added:**
  - `components/pkg/src/kimun/pkg/{capabilities,interface/capabilities}.cljc`: `normalize-capability`, `make-catalog-provider`, `merge-providers`, `provider->mcp-tools` (deriving JSON Schema via `base.schema/schema->json-schema`), `provider->code-mode-entries` (read-only only per D5), `invoke-provider-tool` (read-only write guard).
  - `components/capabilities/` (`brick.edn`, `interface.cljc`, `catalog_test.cljc`): thin `:ops`-ring brick exposing unified `CapabilityProvider` composition to `:face` without growing `ops` (enforced by Rule L5).
- **Updated:**
  - `bases/mcp/src/kimun/mcp/mcp.cljc`: mounts `:providers` dynamically in `all-tools` and dispatches provider-backed tools with D5 read-only enforcement.
  - `components/code-mode/src/kimun/code_mode/code_mode.cljc`: added `catalog-with-entries` for read-only provider capabilities.
  - Wiring files (`bb.edn`, `deps.edn`, `projects/kimun/deps.edn`, `scripts/check_rings.clj`, `kimun/architecture.clj`).
- **Validation (`validation.txt`):**
  - `bb lint`: 319 files, 27 packages ok
  - `bb arch`: 319 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test` (targeted): 4 namespaces, 17 tests, 666 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
