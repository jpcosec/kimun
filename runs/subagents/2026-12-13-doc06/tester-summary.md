# doc06 re-verify — tester pass (light: no `bb test`)

Tree: HEAD `1de87dbf`, dirty as found. `MemAvailable` before the probes: 6.0 GiB (guard 3 GiB).
All probes with `KIMUN_POD=pods/treesitter/target/release/pod-kimun-treesitter` (present) and
`KIMUN_NO_RESIDENT=1`. No edits outside this directory.

## 1-2. Exits

| probe | exit | answer |
|---|---|---|
| `bin/kimun --help` | 0 | 71 lines; lists all 22 groups (`eval` on the `'(...)'` line) |
| `bin/kimun graph --help` | 0 | the group's usage text (no subcommand list) |
| `bin/kimun models --help` | 0 | same |
| `bin/kimun find x` | 6 | `eval/not-available` (retired group, as the note says) |
| `bin/kimun include build` | 6 | ``cli/usage`` "unknown subcommand `inclu…" (retired, as the note says) |
| `bin/kimun include check` | 0 | `ok: true`, all six finding counters 0 |

`(keys main/groups)` = 22: code declare doctor eval extract fields graph include mcp models pkg
plugins render repl resident serve sparql stores types validate view vocab.

## 3. The note's claims against this HEAD: **PASS with two stale clauses**

- Live groups list: **accurate**. It names 21 on purpose and leaves `models` out, which it covers
  in its own sentence; 21 + `models` = the 22 that exist. It also refuses to give a count, and the
  count would already be wrong (says "veintiuno", which was true before `models` was counted).
- `models` incoherence sentence: **still true about the registry, stale about the group**.
  `plugins show models` → `{'origin': 'base', 'commands': []}` (registry unchanged, as it says).
  But the claim "el resto del grupo es `cli/usage` (exit 6)" is now false: `models check` exits 0
  and `models add-field` fails only on its own missing options (exit 6 for `cli/usage` too, so the
  letter holds for that one). Quoted stale text: *"pero `models list` y `models show NAME` contestan
  igual (exit 0 y `models/unknown`) mientras el resto del grupo es `cli/usage` (exit 6)"* — at this
  HEAD the live subcommands are `add-field`, `check`, `list`, `show`.
- `graph` subcommand list: **incomplete**. The note names `data, cycles, node, edges-from, edges-to,
  neighbors, descendants, parent, roots, find`; `graph __nope__` reports
  `[cycles data descendants edges-from edges-to export find neighbors node parent roots]`, i.e.
  **`export` is missing** from the note (added 2026-12-13, `b87de4d0`).

## Verdict

PASS: every probed command exits as documented and `include check` is clean. Two clauses to refresh
when the note is next touched: the `models` group sentence (four subcommands, not two) and the
`graph` subcommand list (add `export`). Neither changes the doc's conclusion, which stands: the
body of `06` is store-era, §1 is the live part, and `18` is the consumer contract.
