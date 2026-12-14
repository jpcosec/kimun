# resident + client-framing + mcp + serve routes — targeted tests + lint (2026-12-14)

- Tree as found: HEAD `65e0d8ae` (matches the order), dirty with JP's WIP. Nothing edited outside this
  directory.
- RAM guard `MemAvailable` before the run: 8.7 GiB (limit 3 GiB). One `bb` at a time under
  `/tmp/kimun-bb.lock`.
- The serve-routes namespace of `test/kimun/face/http/models_fields_test.cljc` is
  **`kimun.face.http.models-fields-test`** (hyphen, from the file name).
- `flock bb test kimun.face.cli.resident-test kimun.face.cli.client-framing-test kimun.face.cli.mcp-test kimun.face.http.models-fields-test`
  → exit 0, `{:test 25, :pass 584, :fail 0, :error 0, :namespaces 4}` (24 s).
  - `kimun.face.cli.resident-test`: 7 tests, 58 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.client-framing-test`: 4 tests, 26 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.mcp-test`: 8 tests, 465 assertions, 0 failures, 0 errors.
  - `kimun.face.http.models-fields-test`: 6 tests, 35 assertions, 0 failures, 0 errors.
- `flock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27 packages`,
  `versions ok: every manifest matches versions.edn`.
- No failures, so nothing to attribute to dirty files. Logs: `bb-test.txt`, `bb-lint.txt`.
