# Wrapper: inside a checkout, the checkout's `bin/kimun` beats `PATH`

No commit. Files: `python/kimun/cli.py`, `python/tests/test_cli.py` (+3 tests),
`python/README.md`.

## The defect this fixes

`resolve_binary` preferred `PATH` over the checkout. In this repo `PATH` holds
`/home/jp/.local/bin/kimun → 2.0.0-alpha.1`, whose `include check` prints **nothing** and exits
0, so a wrapper imported from `python/` answered:

```
cli/unexpected: no JSON envelope on stdout (exit 0)
```

The wrapper you develop was talking to a binary that is not the code you are developing. Naming
the failure (previous pass) made it readable; this makes it stop happening.

## The rule now

1. the `binary` argument;
2. `$KIMUN_BIN`;
3. **this checkout's `bin/kimun`, when the package lives in a checkout**;
4. `kimun` on `PATH` — which is the deployment's answer, because an installation has no
   `bin/kimun` next to it;
5. the checkout's `bin/kimun` as the last resort.

`_installed()` is the switch: `True` when there is no executable `bin/kimun` beside the package.

## Pinned by tests

| test | rule |
|---|---|
| `the_argument_still_wins_inside_a_checkout` | an explicit binary beats everything |
| `kimun_bin_env_is_used_when_no_argument` | `$KIMUN_BIN` is second |
| `inside_a_checkout_the_checkouts_binary_beats_path` | a stale `PATH` binary cannot shadow the checkout |
| `an_installed_package_takes_path` | with no checkout, `PATH` is used |
| `missing_binary_says_how_to_point_at_it` | the error names all four ways |

## Validation

| check | result |
|---|---|
| `resolve_binary()` from `python/` | `/home/jp/proyectos/kimun/bin/kimun` (was the alpha.1 symlink) |
| `include.check(<repo>)` | `{'ok': True, 'staged?': False}`, findings sum 0 (was `cli/unexpected`) |
| mode A — no `KIMUN_BIN` | **60 passed, 10 skipped** (57/10 before) |
| mode B — `KIMUN_BIN=bin/kimun` + `KIMUN_POD` | **70 passed, 0 skipped** (67 before) |
| resolution tests only | 7 passed |
| `bin/kimun include check` / `bb lint` | `"warnings": []` / 165 files, 27 packages |

Log: `validation.log`.
