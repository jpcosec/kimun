# Report: T1c — `.clj-kondo/config.edn` and standalone `bb kondo` gate (L8)

- **Date:** 2026-12-19
- **Added:**
  - `.clj-kondo/config.edn` (18 `:lint-as` mappings for `specir.core`, `declare`, `pkg.bridge`, and `defspec`).
  - `scripts/check_kondo.clj` (runs `clj-kondo --lint components bases` when installed; otherwise validates EDN config and prints install hint with exit 0, or exit 2 with `--strict`).
- **Updated:** `bb.edn` (`kondo` task) and `docs/v2/08-distribucion.md §3` (matching row).
- **Validation (`validation.txt`):**
  - `bb kondo`: exit 0 (`[skip]`, binary not installed on host, 18 `:lint-as` entries validated)
  - `bb test-python`: 4/4 OK
  - `bb lint`: 321 files, 27 packages ok
  - `bb arch`: 321 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
