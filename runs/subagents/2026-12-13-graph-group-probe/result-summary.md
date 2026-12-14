# Probe: the in-flight `graph` group against a fixture (verification, no code touched)

`graph.cljc` is untracked and growing under another agent (`data`, `cycles`, `node`,
`edges-from`, `edges-to`, `neighbors`, `descendants`, `parent`, `roots`, `find`). It is wired in
`main.cljc:36` and works in a fresh process, so it was worth testing rather than reading. No
file of it was edited.

Fixture (`/tmp/gprobe/kimun/app.clj`, committed, `KIMUN_POD` set, `bin/kimun`):

```clojure
(calls api worker) (calls worker db) (calls db cache) (owns api db)
```

## Works

| command | answer |
|---|---|
| `graph neighbors api --relation app/calls` | `count 1`, `[{node worker, direction out}]` |
| `graph descendants api --relation app/calls` | `count 3`, `[worker db cache]` |
| `graph edges-from api` | `count 2` (calls→worker, owns→db) with `context`, `at{file,line}` and the proposition id |
| `graph parent db --relation app/calls` | `count 1`, `[{node worker …}]` |
| `graph roots --relation app/calls` | `count 1`, `[api]` |
| `graph find api` | `count 1`, node `{id api label api kind term …}` |
| `graph data --limit 5` | `nodes` `[api cache db worker]`, edges with keys `id source target relation context at`, `stats` `{nodes edges kinds relations returned-nodes returned-edges}` |

## Two things to look at before it lands

1. **A node id is a bare local name, and a wrong one is an empty answer.** `neighbors
   term:app/api` and `neighbors nosuch` both answer `ok: true, count: 0`; only `api` finds the
   edges. Every other read surface (`declare about`, `declare terms`, `graph find`'s own
   `semantics.term`) speaks bare names too, but `stores ingest`, the plugin contract and
   `graph data`'s `id` all speak canonical `term:…`/`at:…` names, so pasting an id from one to
   the other silently returns nothing. Either resolve the canonical form or reject an unknown
   node id.
2. **`graph data` edges carry `relation`, not `relation_type`.** The graphui plugin's contract
   (docs/v2/18, `kimun-plugin-graphui`) renames it to `relation_type` on purpose, so the two are
   consistent only by documentation — worth a line in the group's docstring so nobody "fixes"
   one to match the other.

Not fixed here: it is in-flight work, and both points are decisions for whoever lands it.

Raw: `probe.log`.
