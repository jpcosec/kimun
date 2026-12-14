# resident stale-answer — targeted tests + lint (2026-12-14)

- Tree: HEAD `964da238`, dirty as found (76 entries, JP's WIP); nothing edited outside this directory.
- RAM guard `MemAvailable` before the run: 5.2 GiB (limit 3 GiB). One `bb` at a time under
  `/tmp/kimun-bb.lock`.
- `flock bb test kimun.face.cli.client-framing-test kimun.face.cli.resident-test` → exit 0,
  `{:test 7, :pass 64, :fail 0, :error 0, :namespaces 2}` (15 s).
  - `kimun.face.cli.client-framing-test`: 3 tests, 19 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.resident-test`: 4 tests, 45 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
