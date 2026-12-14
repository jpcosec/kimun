# Wrapper: `kimun.models` gets the fake-binary tests it was missing

No commit. One file added: `python/tests/test_models.py` (5 tests).

## Why

`models.extract`/`render` were only exercised by the gated real-binary smoke, so the argv they
build was pinned only where a binary happened to be installed. They are the **stable** part of
the surface (`docs/v2/18` §1: "estable"), which is exactly what deserves a test that runs
always.

## The five tests

| test | pins |
|---|---|
| `extract_names_the_model_and_sends_the_document` | `extract Note.edn --input docs/x.md` |
| `extract_needs_a_model` | the wrapper demands it (`TypeError`) instead of building `extract --input …`, which the CLI rejects with `cli/usage: missing MODEL` |
| `render_names_the_model_and_sends_the_payload` | `render Note.edn --data p.json` |
| `render_without_a_model_is_allowed_by_the_cli` | `render --data p.json` (the CLI's own signature has the model optional here) |
| `validate_defaults_to_render_validity` | no `--mode` is sent unless asked, so the CLI's default applies |

Each asserts the full argv with `--format json` first, and reads a canned envelope.

## Coverage after this pass

Every public function/class in `python/kimun/` now appears in a test except the constructors
that are exercised indirectly by the functions that use them:
`cli.KimunError`, `cli.KimunResult`, `ingest.Document`, `ingest.Lost`, `ingest.Ingest`,
`packages.Package`, `packages.list_packages` — `from_json`/`Ingest` are built inside
`ingest_v1` and `list_packages`, which do have tests.

## Validation

| mode | result |
|---|---|
| A — no `KIMUN_BIN` (fake binary) | **57 passed, 10 skipped** (39/10 at the start of this session) |
| B — `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **67 passed, 0 skipped** (49 at the start) |

Per file, mode A: `test_cli` 14, `test_include_and_packages` 12, `test_serve` 9, `test_declare`
6, `test_surface` 6, `test_ingest` 5, `test_models` 5; the two gated files skip (3 + 7).

Log: `validation.log`.
