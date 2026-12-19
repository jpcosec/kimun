# Report: T10a — Offload `grep` (`rg`), `merge3` (`git merge-file`), and lossless `.clj` edits (`rewrite-clj`)

- **Date:** 2026-12-19
- **Changes:**
  - `components/workspace-io/src/kimun/workspace_io/grep.cljc`: added `rg --json` fast path with identical output shape, binary skipping, confinement, and automatic pure-Clojure fallback (`:engine :auto|:rg|:clojure`).
  - `components/workspace-io/src/kimun/workspace_io/provider.cljc` & `interface/provider.cljc`: added `git-merge3` delegating to `git merge-file -p` with `projection/merge3` fallback behind `WorkspaceIO/io-merge3`.
  - `components/workspace-io/src/kimun/workspace_io/clj_edit.cljc` & `interface/clj_edit.cljc`: added lossless top-level form append/remove/replace backed by Babashka's embedded `rewrite-clj`.
  - `components/workspace-io/test/kimun/workspace_io/io_oracle_test.cljc`: differential oracle tests (`rg` vs Clojure, `git merge-file` vs `projection/merge3`, `rewrite-clj` lossless round-trip).
  - `scripts/check_rings.clj`: allowed `"cheshire."` and `"rewrite-clj."` in `kimun.workspace-io.`.
- **D6 outcome (`T10b` decision):** `bb budget` passed with `over_budget: {}` (`cold_local: 7.39s/40s`, `query_warm: 0.17s/8s`, `edit_read: 0.75s/12s`, `resident_warm: 0.18s/6s`), so building a separate Rust `pod-kimun-io` (`T10b`) is deferred as unnecessary.
- **Validation (`validation.txt`):**
  - `bb lint`: 317 files, 27 packages ok
  - `bb arch`: 317 files, 0 `module.other`, 0 cycles, 0 cross-ring violations
  - `poly check`: exit 0
  - `bb test kimun.workspace-io`: 30 tests, 199 assertions, 0 fail, 0 error
  - `bb oracle`: 14 rows, 0 mismatches
  - `bin/kimun include check`: ok
  - `bb budget`: exit 0, `over_budget: {}`
