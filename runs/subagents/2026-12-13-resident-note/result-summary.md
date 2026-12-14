# docs/v2/06: `resident` documented, including the trap that hid the new `graph` group

No commit. One doc section added (`docs/v2/06-superficies-y-cli.md`, between `### mcp` and
`### Recorrido observable de una mutación`) plus the validation log.

## The finding, reproduced

`kimun <grupo> …` talks to the per-project resident server when one is alive, and **that
server freezes the group map it started with**. A group added afterwards does not exist for
it but does for a fresh process:

```
$ bb -cp src:resources -e "(… (m/run [\"graph\" \"data\" \"--limit\" \"1\"] {} \".\"))"
:ok true  :stats-nodes 5779                      ; fresh process, sees the new group

$ ./bin/kimun graph data --limit 1                ; resident pid 237305, started before it
{"ok": false, "error": {"type": "cli/usage",
 "message": "unknown subcommand `graph data`; known: ", …}}
```

`kimun resident stop` is what unsticks it. The section says that, names the socket/lock
location and `--idle-ms`, and states that this holds for any face added to `groups` in
`main.cljc` — so the next person adding a group does not lose an hour to it.

Nothing was stopped: the resident is shared state in this checkout and the `graph` group is
in-flight, not mine.

## Validation of the tree as it stands (with the in-flight `graph` group)

| check | result |
|---|---|
| `bb lint` | rings and docstrings ok: **165 files**, 27 packages |
| `bb test` (full, `KIMUN_POD` set) | **805 tests, 7536 assertions, 0 failures, 0 errors**, 137 namespaces |
| `bb oracle` | 14 rows, 0 mismatches |
| `bin/kimun include check` | `"warnings": []` |
| `deskops graph missing --root .` | `No missing graph references found.` |

So the untracked `graph.cljc` + its `main.cljc`/`specs.cljc` wiring are green in the suite
(165 files vs 164 before: the new namespace is counted by `lint`), and none of the document
edits of this session broke anything.
