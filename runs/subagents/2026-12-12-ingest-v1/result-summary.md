# Ingest v1: kimun reads an SLDB v1 store without touching sldb

Task: `desk/tasks/task-ingest-v1-kimun-lee-un-store-sldb-v1-sldb-sin-tocar-sldb.md`
(docs/v2/12 `RS1`, owner 2026-12-12). No commit. Nothing under
`/home/jp/proyectos/SLDB_1` was written: only `cp -r` out of it and reads.

## What exists now

- `src/kimun/ops/ingest.cljc` — `ingest`, `models`, `document-files`, `record`,
  `supported-value?`, `ingest-document`. Read-only: no write, move or delete anywhere.
- `src/kimun/lib/models/payload.cljc` — the YAML payload parse (ring contract: `ops` may
  require only `clojure.`/`babashka.`, so `clj-yaml` lives in `lib.models`).
- `src/kimun/face/cli/commands/stores.cljc` — `stores ingest --from-v1 PATH` (envelope
  `{:ok :command :data {:documents :lost :summary}}`), plus `:from-v1` in its spec and in
  `kimun.face.cli.specs`.
- `test/kimun/ops/ingest_test.cljc` (9 tests, 28 assertions) and the fixture
  `test/fixtures/v1-store/` (4 payloads, one per loss reason).

## Decisions implemented

- **B1 — fixture by provenance.** `test/fixtures/v1-store/` was written from shapes sampled
  read-only from `SLDB_1/deskops/.sldb` (envelope keys `name path source_hash content_hash
  field_hashes semantic_tags provenance`, `models:` entries with `model_ref`), trimmed, plus one
  case per loss reason. The v1 loader is never run against it.
- **B2 — an unmappable model is a per-document `:lost`, never a hard error.** A document whose
  directory is not declared in `store.yaml models:` is reported and the walk continues. The one
  hard error is `:ingest/unreadable-store` (not a directory, `store.yaml` missing, or not a YAML
  mapping).
- **B3 — payloads only.** Input set = every `*.yaml` under `core/documents/**`, sorted. `links`
  and `include:` globs are never resolved; a payload's `path` and `source_hash` are recorded
  exactly as v1 wrote them; `index.sqlite` is never consulted.
- **B5 — closed `:lost` vocabulary**, documented in the ns docstring, one entry per dropped
  document or field with the document id: `:unmappable-model`, `:unknown-field`,
  `:missing-payload`, `:unsupported-field-type`.
- **Emit shape (one, documented, pinned by tests):**
  `{:id :model :path :fields {...} :hashes {:source :content :fields {}}}` — v1's envelope keys
  are lifted into `:id`/`:path`/`:hashes` instead of repeated as fields.

## Validation

| check | result |
|---|---|
| `bb lint` | rings and docstrings ok: 164 files, 27 packages |
| `bb test kimun.ops.ingest-test` | 9 tests, 28 assertions, 0 failures, 0 errors |
| `bb oracle` | 14 rows, 0 mismatches |
| `bin/kimun include check` | `"warnings": []`, all counts 0 |

Read-only run against a temp copy of the real store:

```
cp -r SLDB_1/deskops/.sldb /tmp/v1-deskops-copy
find /tmp/v1-deskops-copy/core/documents -name '*.yaml' | wc -l   ->  8
kimun stores ingest --from-v1 /tmp/v1-deskops-copy
  summary: {"input": 8, "documents": 8, "lost": 0, "lost-documents": 0,
            "lost-fields": 0, "by-reason": {}, "models": 28}
```

`input 8 = documents 8 + lost-documents 0`, matching the file count exactly. Every real payload
carries only v1's envelope keys (verified: the union of keys over the 8 files is
`content_hash field_hashes name path provenance semantic_tags source_hash`), so
`fields` is `{}` for them and the document's own field *values* stay where v1 keeps them — in the
`.md` at `path`. Field names and their hashes come through in `hashes.fields`.

## Not done (out of scope here)

Python wrapper, plugin wiring, any write back into a v1 store, `index.sqlite` handling,
resolution of `links`/`include:` globs, and the `docs/v2/10-escala.md` note (no fitting place was
found for it in this pass).
