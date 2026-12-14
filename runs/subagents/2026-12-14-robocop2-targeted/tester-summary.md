# Tester targeted run — HEAD 8e290bad (robocop2)

- RAM guard: `free -h` → MemAvailable 10 GiB (> 3 GiB), OK.
- Command: `flock /tmp/kimun-bb.lock env KIMUN_POD=pods/treesitter/target/release/pod-kimun-treesitter bb test kimun.lib.declare.include-test kimun.face.cli.vocab-test kimun.ops.doctor-test`
  - exit 0; tree-sitter pod: available.
  - `kimun.face.cli.vocab-test`: 4 tests, 25 assertions, 0 failures, 0 errors (1 713 ms)
  - `kimun.lib.declare.include-test`: 7 tests, 40 assertions, 0 failures, 0 errors (9 ms)
  - `kimun.ops.doctor-test`: 12 tests, 57 assertions, 0 failures, 0 errors (41 213 ms)
  - total: `{:test 23, :pass 122, :fail 0, :error 0, :namespaces 3}` in 42 s
- Command: `flock /tmp/kimun-bb.lock env KIMUN_POD=pods/treesitter/target/release/pod-kimun-treesitter bb lint`
  - exit 0: rings and docstrings ok: 166 files, 27 packages; versions ok: every manifest matches versions.edn.
- Warnings (not failures): Babashka 1.13.219 installed, project asks for 1.13.231.
- Working tree note: prior worker action left untracked `runs/subagents/20261127-*` and uncommitted desk drawer removals (8 stale entries removed); no edits made by this tester besides this file.
