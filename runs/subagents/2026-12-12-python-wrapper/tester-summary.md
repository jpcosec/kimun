# Tester validation — python wrapper (2026-12-12)

Independent, no edits. MemAvailable 2.0 GiB at start (lowest seen, guard minimum), 3.2–4.5 GiB
during pytest. No bb needed for the change; `bb lint` run once at the end: 164 files, 27 packages,
versions ok.

## Verdict: PASS with 3 defects (1 blocking for the documented invocation, 2 contract gaps)

### 1. `python3 -m pytest python/tests -q` from repo root — **FAIL (collection error)**

`5 errors in 0.11s`, all `ImportError: cannot import name 'KimunError' from 'kimun' (unknown
location)`. Cause: the repo root has a Clojure-side `kimun/` directory (declarations), which wins
over `python/kimun` as a namespace package when cwd is on `sys.path`. Not a wrapper bug, but the
documented invocation does not work; `cd python && pytest tests` and `PYTHONPATH=python` both do.

- With `PYTHONPATH=python`: **37 passed, 7 skipped** — the 7 skips are
  `tests/test_real_binary.py` with reason «real-binary smoke: set KIMUN_BIN to an executable kimun».

### 2. Smoke binary `KIMUN_BIN=/tmp/kimun-smoke/…linux-amd64/bin/kimun` — PASS

**43 passed, 1 skipped**. Skip reason: `tests/test_real_binary.py:115` — «binary predates
`stores ingest --from-v1`: Unknown option: --from-v1» (the alpha.1 bundle predates ingest; expected).

### 3. Dev binary `KIMUN_BIN=bin/kimun` + `KIMUN_POD=…/pod-kimun-treesitter` — PASS

**44 passed, 0 skipped, 0 failures.**

### 4. Import surface — 21/23 of doc §6 names present

- Present: `cli.run`, `cli.envelope_to_exit`, `cli.KimunError`, `cli.KimunResult`, `ingest.ingest_v1`,
  `ingest.Document`, `ingest.Lost`, `models.extract/render/validate`, `declare.read/add/anchors/
  terms/about/generate`, `packages.check`, `packages.mount`, `include.check`, `include.plan`,
  `serve.client`.
- **Missing `kimun.cli.Envelope`** (doc `18 §6:103` lists it; no alias anywhere).
- **`kimun.packages.list` missing** — module exposes `list_packages` (`packages.py:56`), while
  §6 specifies `list(project, ring=None)`.
- `grep -rn 'import sldb|from sldb' python/` → **0**.
- Canned returns in wrappers: only `include.py:40` `return {"asked" …, "summary": data.get(...) …}`,
  a reshape of a real payload — not a fabricated answer. No other `return {` hits.

## Notes

- Item-1 path shadowing (`kimun/` at repo root vs `python/kimun`) should be fixed by the documented
  run command (e.g. `cd python`) or a `pythonpath`/`rootdir` setting in `python/pyproject.toml`.
- `Envelope` and `packages.list` are the two doc/API mismatches to reconcile.
