# Python wrapper over kimun (docs/v2/18 §6)

Task `task-wrapper-python-de-kimun-…`. No commit. Everything lives under `python/` + this
evidence + the task file.

## What exists

`python/kimun/` — stdlib only, no sldb import anywhere (asserted by a test that parses every
module's AST):

| module | surface (docs/v2/18 §6) |
|---|---|
| `cli` | `run`, `envelope_to_exit`, `KimunResult`, `KimunError`, `resolve_binary`, `parse_envelope`, `command_argv`, `BIN_ENV` |
| `ingest` | `ingest_v1`, `Document`, `Lost`, `Ingest`, `LOSS_REASONS` (the command's closed vocabulary) |
| `models` | `extract`, `render`, `validate` |
| `declare` | `read`, `add`, `anchors`, `terms`, `about`, `members`, `generate`, `preview` |
| `packages` | `check`, `list_packages`, `locked`, `mount`, `Package` |
| `include` | `check`, `plan` |
| `serve` | `client`/`Client` with `health`, `sense`, `schema`, `graph`, `ast`, `extract`, `render`, `eval_`, `query`, `save` |

Binary resolution, in the documented order: `binary=` arg → `$KIMUN_BIN` → `kimun` on `PATH`
→ this checkout's `bin/kimun`. `FileNotFoundError` names all four.

## Verified against the real thing, not assumed

- **`--format json` is a global option** and is accepted before the group and after it
  (`bin/kimun --format json declare read` and `bin/kimun declare read --format json` both
  answered the same envelope); the wrapper puts it first (`cli.command_argv`).
- **Envelope shape**: `{:ok :command :store :revision :data :warnings}` and
  `{:ok false :error {:type :message :data} :exit}`, taken from a real failing run
  (`bin/kimun pkg check --ring 9` → `cli/usage`, exit 6) and a real success
  (`bin/kimun declare read`).
- **Routes/methods** from `src/kimun/face/http/routes.cljc:268-289`: `GET /health`,
  `/stores/sense`, `/schema`, `/graph`, `/ast`, `/extract`, `/render`; `POST /db/query`,
  `/api/eval`, `/save`. `eval_` posts `{code, write?}` and is read-only by default, as
  `/api/eval` documents.

## Two CLI facts found while wiring (reported, not fixed)

1. **`stores ingest --from-v1` fails when the cwd walks up to a store.** From a directory
   with `.kimun`/`.sldb` in an ancestor, the CLI takes its store surface and rejects the
   option (`org.babashka/cli: Unknown option: --from-v1`, `cause: restrict`), while the same
   command from a neutral cwd answers `ok: true`. The wrapper documents it and its tests run
   the ingest from a neutral project.
2. **`extract` needs a real descriptor.** `--model` is mandatory in practice (`cli/usage:
   missing MODEL`) and the descriptor must be the full shape (`:model/name` string,
   `:template` string, `:fields` vector of maps with `:name` and `:description`).
   `models.extract(document, model)` makes the model a required argument instead of building
   a command that cannot work.

## Tests — three modes, all green

| mode | command | result |
|---|---|---|
| A. no kimun installed | `python3 -m pytest python/tests -q` | **37 passed, 7 skipped** |
| B. published bundle | `KIMUN_BIN=/tmp/kimun-smoke/kimun-2.0.0-alpha.1-linux-amd64/bin/kimun …` | **43 passed, 1 skipped** (the bundle predates `stores ingest --from-v1`) |
| C. repo HEAD | `KIMUN_BIN=/home/jp/proyectos/kimun/bin/kimun …` | **44 passed, 0 skipped** |

The 7 skips in A are the real-binary smoke, skipped because `KIMUN_BIN` names no executable:
the suite is green on a machine that has never installed kimun.

Anti-mock: `tests/conftest.py` writes a fake binary that answers canned envelopes and exits
with their codes — a double for the *process boundary*, never for the wrapper. Every wrapper
runs `subprocess.run`, parses real JSON and raises from a real envelope; `test_serve.py` runs
a real `http.server` and the client sends real requests with a real `Authorization` header.

Log: `pytest.log` (all three modes). No `bb` runs were needed for this task.

---

# Fix pass (tester PASS-with-defects)

Tester: `runs/subagents/2026-12-12-python-wrapper/tester-summary.md`. Three defects fixed;
no commit. Files: `python/pyproject.toml`, `python/tests/conftest.py`, `python/kimun/cli.py`,
`python/kimun/packages.py`, `python/kimun/__init__.py`, `python/tests/test_surface.py`.

## 1. BLOCKING — collection from the repo root

From `/home/jp/proyectos/kimun`, `python3 -m pytest python/tests -q` failed with
`ImportError: cannot import name 'cli' from 'kimun' (unknown location)`:
`python3 -m pytest` puts the cwd first on `sys.path`, so `kimun` resolved to the repo's
`kimun/` **declarations directory** (a namespace package, `__file__ is None`) instead of
`python/kimun`.

Fixed in `python/tests/conftest.py`, which runs before any test module imports:

```python
_PACKAGE_ROOT = str(Path(__file__).resolve().parents[1])
if sys.path[:1] != [_PACKAGE_ROOT]:
    sys.path.insert(0, _PACKAGE_ROOT)
if sys.modules.get("kimun") is not None and getattr(sys.modules["kimun"], "__file__", None) is None:
    del sys.modules["kimun"]  # the stray namespace package, if the interpreter cached it
```

Plus `pythonpath = ["."]` in `python/pyproject.toml` `[tool.pytest.ini_options]`, which makes
a `cd python` run independent of the conftest too.

## 2. `kimun.cli.Envelope`

`Envelope = KimunResult` (same class, the name docs/v2/18 §6 lists), exported from
`kimun` and from `kimun.cli`; `KimunResult` stays.

## 3. `kimun.packages.list`

`list(project, ring, *, binary, timeout)` delegates to `list_packages` (kept). The module
calls no builtin `list` after the definition.

## Re-run — every invocation mode

| mode | command | result |
|---|---|---|
| A | root, no `KIMUN_BIN` | **39 passed, 7 skipped** |
| B | root, `PYTHONPATH=python` | **39 passed, 7 skipped** |
| C | `cd python && pytest -q` | **39 passed, 7 skipped** |
| D | root, `KIMUN_BIN` = repo `bin/kimun` + `KIMUN_POD` | **46 passed, 0 skipped** |
| E | root, `KIMUN_BIN` = published bundle | **45 passed, 1 skipped** (bundle predates `--from-v1`) |

A/B/C are the same 39+7 counts, so the three documented ways to invoke the suite agree; the
7 skips are the real-binary smoke (no `KIMUN_BIN`), as before. `bb lint` still clean
(164 files, 27 packages). Log: `fix-pytest.log`.
