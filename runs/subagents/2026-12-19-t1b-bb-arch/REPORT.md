# T1b — Standalone `bb arch` gate (`L7`)

## What changed
- `scripts/check_arch.clj`: self-indexes all productive Clojure/CLJC source files under `components/*/src` and `bases/*/src` via `kimun/architecture.clj`, failing (exit 1) on read errors, classification mismatches, `module.other` entries, cycles, or forbidden cross-ring requires. Exits 7 when the tree-sitter pod is unavailable.
- `bb.edn`: adds `arch` task separate from fast `bb lint`.
- `docs/v2/08-distribucion.md §3`: documents `bb arch` (keeps `tests/test_bb_tasks.py` green).
- `desk/drawer/plans/polylith-bricks-y-repl/README.md`: marks `T1a` (`d891d3c1`) and `T1b` done.

## Validation (`validation.txt`)
- `bb arch`: exit 0 (`arch ok: 302 files, 0 module.other, 0 cycles, 0 cross-ring violations`)
- `bb lint`: exit 0 (`rings and docstrings ok: 302 files, 27 packages`; `versions ok: every manifest matches versions.edn`)
- `bb test-python`: exit 0 (`Ran 4 tests in 0.014s — OK`)
- `bb test kimun.architecture-self-index-test kimun.lint-test`: exit 0 (`{:test 13, :pass 138, :fail 0, :error 0, :namespaces 2}`)
- `poly check`: exit 0
- `bin/kimun include check`: exit 0
