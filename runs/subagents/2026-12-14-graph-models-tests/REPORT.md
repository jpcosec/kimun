# Targeted tests + lint — 2026-12-14

- Tree as found: HEAD `b0dabe73`, 78 dirty entries (21 modified tracked, 42 untracked). Nothing edited
  except this directory.
- RAM guard: `MemAvailable 9.2Gi` before starting (limit 3GiB). One `bb` at a time under
  `/tmp/kimun-bb.lock`.
- Command: `flock /tmp/kimun-bb.lock bb test kimun.face.cli.graph-test kimun.face.cli.models-test kimun.ops.graph-ops-test`
  → exit 0, `{:test 20, :pass 204, :fail 0, :error 0, :namespaces 3}` (9 s).
  - `kimun.face.cli.graph-test`: 9 tests, 114 assertions, 0 failures, 0 errors.
  - `kimun.face.cli.models-test`: 5 tests, 56 assertions, 0 failures, 0 errors.
  - `kimun.ops.graph-ops-test`: 6 tests, 34 assertions, 0 failures, 0 errors.
- Command: `flock /tmp/kimun-bb.lock bb lint` → exit 0, `rings and docstrings ok: 166 files, 27
  packages`, `versions ok: every manifest matches versions.edn`.
- No failures to attribute. For the record, the dirty files are JP's in-progress work
  (`.github/workflows/{ci,release}.yml`, `README.md`, `docs/v2/{05,12}`, `python/kimun/*`,
  `python/README.md`, `desk/*`, `.sldb/store.yaml`, …); none of the three namespaces reads them.
- Logs: `bb-test.txt`, `bb-lint.txt` in this directory.
