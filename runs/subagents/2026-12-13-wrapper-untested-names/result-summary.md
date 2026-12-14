# Wrapper: the five §6 names that had no test, and the lie one of them told

No commit. Files: `python/kimun/include.py` (a real fix), `python/kimun/cli.py` (a named
failure), `python/tests/test_include_and_packages.py` (new, 12 tests), `python/tests/test_cli.py`
(+1), `python/README.md`.

## What was wrong

`docs/v2/18` §6 lists `kimun.include.plan`; the wrapper implemented it against a shape
`include check` does not produce. Probed on this repo: the command's `:data` is
`{:ok :staged? :findings {bucket -> count}}` — **counts per bucket, no paths**. The old `plan`
looked for `buckets`/`drift` *lists* of paths, so it answered `{asked, flags: {}, summary: {}}`
on every real call — a silently empty answer, and no test noticed.

`plan` now answers what the surface can answer and says so in its docstring:

```
{'asked': [...], 'ok': True, 'staged': False, 'drift': 0}
{'declared-missing': 0, 'declared-not-in-store': 0, 'declared-not-tracked': 0,
 'store-tracked': 0, 'store-undeclared': 0, 'tracked-undeclared': 0}
```

`flags` is gone rather than faked: which of `asked` drifts is not something `include check`
reports today.

## The five names, now tested

`include.plan`, `packages.locked`, `packages.mount`, `models.validate`,
`declare.preview` had no test anywhere in `python/tests/`. The new file pins the argv each
builds (with `--format json` first) and the answer each parses: the counts of `include check`,
`locked` keeping only `origin == "locked"`, `mount` checking the project that owns the lock and
raising `FileNotFoundError` without one, `validate` sending `--input`/`--data` and its `--mode`
(and `ValueError` when given both or neither), `preview` naming its subcommand and paths.

## A second finding: an old `kimun` on PATH fails silently

`/home/jp/.local/bin/kimun` is a symlink to the **2.0.0-alpha.1** bundle, and that release's
`include check` prints **nothing** and exits 0. The wrapper resolved it (PATH comes before the
checkout, by design) and raised the cryptic `no JSON envelope on stdout (exit 0)`.

Now `cli.run` separates the two cases and names the binary:

```
cli/unexpected | /home/jp/.local/bin/kimun wrote nothing on stdout (exit 0): this is not a
kimun that answers envelopes, so pin KIMUN_BIN to the binary meant
```

with `:empty-stdout true` and `:binary` in the error data, and `python/README.md` warns that
`PATH` shadows the checkout and that pinning `KIMUN_BIN` is what makes the version explicit.

## Validation

| mode | result |
|---|---|
| A — no `KIMUN_BIN` (fake binary) | **52 passed, 10 skipped** (was 39/10 before this pass: +13 tests) |
| B — `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **62 passed, 0 skipped** (was 49) |

Log: `validation.log`.
