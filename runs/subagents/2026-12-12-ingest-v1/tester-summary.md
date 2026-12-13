# Tester validation — ingest v1 (2026-12-12)

Task: `desk/tasks/task-ingest-v1-kimun-lee-un-store-sldb-v1-sldb-sin-tocar-sldb.md`.
Independent, no code edits. MemAvailable 5.2–5.7 GiB; one bb at a time under
`flock /tmp/kimun-bb.lock`. Log: `tester-validation.log`.

## Verdict: PASS (4/4)

### 1. Checks — PASS

| check | result |
|---|---|
| `bb lint` | 164 files, 27 packages; `versions ok`; exit 0 |
| `bb test kimun.ops.ingest-test kimun.face.cli.main-test` | 17 tests, 129 assertions, 0 fail, 0 error (ingest-test 9/28; main-test 8/101) |
| `bb oracle` | 14 rows, 0 mismatches |
| `bin/kimun include check` | `ok: true`, all six findings 0, `warnings: []` |

Nearest stores-CLI coverage: no `stores_test.cljc` exists; the `stores` surface is exercised in
`kimun.face.cli.main-test` (uses `command ns` list incl. `kimun.face.cli.commands.stores`). No test
calls `stores ingest` itself beyond `kimun.ops.ingest-test`.

### 2. Fixture probe — PASS

`bin/kimun stores ingest --from-v1 test/fixtures/v1-store --format json`:

- `summary`: `input 4, documents 2, lost 4, lost-documents 2, lost-fields 2, models 2`
- `by-reason`: `{missing-payload 1, unknown-field 1, unmappable-model 1, unsupported-field-type 1}`
- `:lost` reasons emitted: `unmappable-model, unknown-field, unsupported-field-type, missing-payload`
  — all four vocabulary entries present in one run.
- `emitted + lost = input`: 2 + 2 = 4 ✔; `lost = lost-documents + lost-fields` (2 + 2 = 4) ✔.
- Vocabulary is closed and split by kind in `src/kimun/ops/ingest.cljc:218-219`; test asserts the
  closed set (`ingest_test.cljc:82`).

### 3. Real store — PASS

- `cp -r /home/jp/proyectos/SLDB_1/deskops/.sldb /tmp/v1-tester-copy`: 8 `*.yaml` under
  `core/documents`.
- `stores ingest --from-v1 /tmp/v1-tester-copy` → `input 8, documents 8, lost 0, lost-documents 0,
  lost-fields 0, models 28`. 8 files = 8 emitted + 0 lost ✔.
- All 8 real documents have `fields {}` (v1 envelope only: `name path source_hash content_hash
  field_hashes semantic_tags provenance`); field names/hashes come through in `hashes.fields`.
- Re-run with a second copy and a sha256 of the whole store tree before/after: identical
  (`01cf87b0…800a2`) — ingest is read-only. No write/spit/io-writer/delete call in
  `src/kimun/ops/ingest.cljc` (grep empty).

### 4. SLDB_1 untouched — PASS (report only)

- `git -C /home/jp/proyectos/SLDB_1/deskops status --short` shows only untracked `??` entries
  (`build/`, `desk/lifecycle/*.md`, `desk/tasks/*`, `runs/subagents/index.jsonl`, `.sldb_cache/*`,
  `.sldb/core/index.sqlite-*`, `.sldb/store.yaml`), all with mtime 00:28–00:29 local — 9+ minutes
  before this tester run (00:38). No modified tracked files.

## Notes

- `stores ingest` has no CLI-level test of its own (envelope/spec covered indirectly via
  `main-test`); behavior is pinned at the `kimun.ops.ingest` layer.
- Real-store payloads carry no field values in v1's envelopes, so `fields {}` on all 8 is expected,
  not a loss.
