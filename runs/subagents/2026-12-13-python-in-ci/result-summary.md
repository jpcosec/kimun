# The Python wrapper suite now has a gate: `ci.yml` and `release.yml`

No commit. Two workflow files, one step each.

## The gap

`python/tests` grew to 57 always-on tests through this session, and **nothing ran it**. CI
(`ci.yml`) ran the semantic adapter's pytest, `bb lint`, `bb test`, `bb oracle`, the uberjar
smoke and a local bundle — no `python/`. The release build (`release.yml`) had the same hole,
so a broken wrapper could ship.

## The step (identical in both)

```yaml
      - name: Python wrapper tests (kimun.cli / kimun.serve contract)
        run: PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests -q
```

Why that command and no other:

- **the adapter venv's python** is the interpreter both workflows already create with
  `bb semantic-env`, and it already has pytest — no new install, no network;
- **`PYTHONPATH=python`** makes `import kimun` resolve to the wrapper even though the repo
  root also holds a `kimun/` declarations directory (the same trap
  `python/tests/conftest.py` guards against);
- **no `KIMUN_BIN`** on purpose: the 10 real-binary tests skip, which is exactly the claim of
  `docs/v2/18` §6 — the contract is checkable without a kimun installed.

In `ci.yml` it sits after the adapter tests and before `bb lint`; in `release.yml` after
`Create semantic adapter venv and run adapter tests`, before `bb lint && bb test && bb oracle`.

## Validation

| check | result |
|---|---|
| the exact command, repo root | **57 passed, 10 skipped** |
| the same with `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **67 passed, 0 skipped** |
| `yaml.safe_load` on both workflows | parses; jobs unchanged (`test`/`lean`, `pod`/`build`/`publish`) |
| `bb lint` | rings and docstrings ok: 165 files, 27 packages |
| `bin/kimun include check` | `"warnings": []` |
| `deskops doctor` | `Desk is healthy, with 2 alert(s)` |

The step is proven locally against the same interpreter CI uses; the only thing not exercised
here is GitHub's runner itself.

Log: `validation.log`.
