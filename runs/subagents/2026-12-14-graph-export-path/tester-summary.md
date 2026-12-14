# graph export -o path/forbidden — targeted tests + lint (2026-12-14)

- Tree as found: **HEAD `936ff9b4`** (the order said `590b4204`; a commit landed on top), dirty with JP's
  WIP. Nothing edited outside this directory.
- RAM guard `MemAvailable` before the run: 8.3 GiB (limit 3 GiB). One `bb` at a time under
  `/tmp/kimun-bb.lock`.
- `flock bb test kimun.face.cli.graph-test kimun.ops.graph-ops-test` → exit 0,
  `{:test 16, :pass 161, :fail 0, :error 0, :namespaces 2}` (1 s).
  - `kimun.face.cli.graph-test`: 10 tests, 127 assertions, 0 failures, 0 errors.
  - `kimun.ops.graph-ops-test`: 6 tests, 34 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
