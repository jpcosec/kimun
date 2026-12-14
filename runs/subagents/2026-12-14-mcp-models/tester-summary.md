# mcp models add-field/remove-field — targeted tests + lint (2026-12-14)

- Tree: HEAD `89a72f61` (evidence written at `4d43cbfa`, which only touched `docs/v2/18`). Dirty as found
  (76+ entries, JP's WIP); nothing edited outside this directory.
- RAM guard `MemAvailable` before the runs: 5.4 GiB (first check) and 3.9 GiB (before `bb test`);
  limit 3 GiB. One `bb` at a time under `/tmp/kimun-bb.lock`.
- Exact mcp namespace: `kimun.face.cli.mcp-test` (file `test/kimun/face/cli/mcp_test.cljc`); there is no
  `kimun.face.mcp-test`.
- `flock bb test kimun.face.cli.models-test kimun.face.cli.mcp-test` → exit 0,
  `{:test 13, :pass 532, :fail 0, :error 0, :namespaces 2}` (11 s).
  - `kimun.face.cli.mcp-test`: 7 tests, 462 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.models-test`: 6 tests, 70 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
