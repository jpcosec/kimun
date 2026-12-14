# resident status (frozen groups) — targeted tests + lint (2026-12-14)

- Tree as found: HEAD `8cdd77b9` (matches the order), dirty with JP's WIP. Nothing edited outside this
  directory.
- RAM guard `MemAvailable` before the run: **3.3 GiB** (limit 3 GiB — close, but above; noted so the
  next reader knows the machine was loaded). One `bb` at a time under `/tmp/kimun-bb.lock`.
- `flock bb test kimun.face.cli.resident-test kimun.face.cli.client-framing-test` → exit 0,
  `{:test 12, :pass 88, :fail 0, :error 0, :namespaces 2}` (29 s).
  - `kimun.face.cli.resident-test`: 8 tests, 62 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.client-framing-test`: 4 tests, 26 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
