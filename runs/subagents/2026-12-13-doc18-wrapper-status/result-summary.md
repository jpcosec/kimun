# docs/v2/18: the Python wrapper exists — §6 and §7 say so now

Follow-on to RS2 (`18` wrote "nada de esto existe todavía" on 2026-12-12; the wrapper landed on
2026-12-13 in `python/kimun/`). No commit.

## What changed

- **§6 title and opening**: "Envoltorio Python: la superficie que implementará la tarea
  siguiente" → "`python/kimun` (implementado el 2026-12-13)", with the sentence that says the
  table is implemented with the standard library and no Clojure import, naming the seven
  modules and `python/tests/`. The table itself is untouched: it was written against real
  consumer usage and is what the code implements, including `kimun.cli.Envelope` (same type as
  `KimunResult`) and `kimun.packages.list`.
- **§7 non-guarantee**: "el envoltorio Python no existe" → "existe pero es **alpha**: cubre los
  nombres de esa tabla sobre el CLI y `serve`, y su forma puede crecer; el camino estable fuera
  de Clojure sigue siendo el CLI por subprocess con el envelope de §5."
- **`12` fila `RS2`**: appended that the wrapper is implemented (46 tests green with
  `KIMUN_BIN`), so RS2 has no open work — what remains is what `18 §7` declares out of
  guarantee.

## Verification

| check | result |
|---|---|
| `python3 -m pytest python/tests -q` (no `KIMUN_BIN`) | **39 passed, 10 skipped** |
| `KIMUN_BIN=bin/kimun KIMUN_POD=… python3 -m pytest python/tests -q` | **49 passed, 0 skipped** |
| `import kimun` → seven modules + `Envelope is KimunResult` + `packages.list` callable | ok |
| `bin/kimun include check` | `"warnings": []` |
| `deskops doctor --root .` | 0 errors, 2 alerts |

The 49/0 run is the real proof the §6 table is implemented: every name is importable
(`python/tests/test_surface.py`) and the graphui plugin test exercises a governed command
through the wrapper.

## Found while verifying: a stale resident hides a new group

The tree carries an in-flight `graph` group (`src/kimun/face/cli/commands/graph.cljc`
untracked, routed from `main.cljc:36`). It works in a **fresh** process:

```
$ bb -cp src:resources -e "(… (m/run [\"graph\" \"data\" \"--limit\" \"1\"] {} \".\"))"
:ok true  :stats-nodes 5779
```

but not through `bin/kimun`, which talks to the resident server this checkout already had
running (pid 237305, started before the group existed):

```
$ ./bin/kimun graph data --limit 1
{"ok": false, "error": {"type": "cli/usage",
 "message": "unknown subcommand `graph data`; known: ", …}}
```

`kimun resident stop` (or letting it idle out) is what makes a newly added group visible; the
dispatch map is fixed when the server starts. Recorded, not acted on: the resident is shared
state and the `graph` group is not mine and not committed. Note for whoever lands it — and a
reason `docs/v2/18` §1 still says "no hay grupo `graph`": that row is true of the shipped CLI
and becomes stale the day `graph` commits.

Raw: `stale-resident.txt`.
