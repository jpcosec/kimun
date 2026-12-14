# graph export --relation fix — targeted tests + lint (2026-12-14)

- Tree as found: **HEAD `52d1213c`** (the order said `357374e7`; a commit landed on top), dirty with
  JP's WIP. Nothing edited outside this directory.
- RAM guard `MemAvailable` before the run: 8.0 GiB (limit 3 GiB). One `bb` at a time under
  `/tmp/kimun-bb.lock`.
- `flock bb test kimun.face.cli.graph-test kimun.ops.graph-ops-test` → exit 0,
  `{:test 16, :pass 168, :fail 0, :error 0, :namespaces 2}` (1 s).
  - `kimun.face.cli.graph-test`: 10 tests, 134 assertions, 0 failures, 0 errors.
  - `kimun.ops.graph-ops-test`: 6 tests, 34 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
