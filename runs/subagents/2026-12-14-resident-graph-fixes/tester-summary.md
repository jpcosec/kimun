# resident ping frozen groups + graph data --relation empty — targeted tests + lint (2026-12-14)

- Tree as found: **HEAD `dc43c4b8`** (the order said `ad6c4f2d+c9fdfd4b`; commits landed on top), dirty
  with JP's WIP. Nothing edited outside this directory.
- RAM guard `MemAvailable` before the run: 9.1 GiB (limit 3 GiB). One `bb` at a time under
  `/tmp/kimun-bb.lock`.
- `flock bb test kimun.face.cli.graph-test kimun.face.cli.resident-test kimun.face.cli.client-framing-test`
  → exit 0, `{:test 20, :pass 211, :fail 0, :error 0, :namespaces 3}` (14 s).
  - `kimun.face.cli.client-framing-test`: 4 tests, 25 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.graph-test`: 10 tests, 134 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.resident-test`: 6 tests, 52 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
