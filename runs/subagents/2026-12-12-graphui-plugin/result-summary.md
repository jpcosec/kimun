# kimun-plugin-graphui: Ring 1 vocabulary + Ring 4 `graphui snapshot`

New repo `/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui`, initial commit
**`7f1bb71`** (`7f1bb71643c77e3cc60568fe480bc4a763748e1c`). Nothing in `SLDB_1` touched (it
was read-only reference for the retired contract), nothing in the kimun tree changed.

## Files

| file | what |
|---|---|
| `README.md` | the `kimun-graphui-1` contract, position/snapshot_created_at rationale, non-compat note, host pinning |
| `kimun.lock.edn` | pins `graphui/onto` and `graphui/cli` by relative path (mirrors the deskops plugin) |
| `packages/graphui/onto/pkg.edn` + `src/graphui/onto.clj` | Ring 1: 10 relations for the contract fields, classes `GraphSnapshot`/`UINode`/`UIEdge`, three SHACL shapes (deskops `onto` shape) |
| `packages/graphui/cli/pkg.edn` + `src/graphui/cli.clj` | Ring 4: `def-plugin graphui`, `def-command graphui snapshot` (`:read-only true`, MCP metadata), node/edge/label derivation, `d-q` over `:prop/*` |

## E2E from a temp host (`/tmp/graphui-host`, described in `host.md`)

Host: `kimun/app.clj` with four declarations (`owns`, `calls`, `documented-by`, `titled`);
`kimun.lock.edn` pins both packages with
`../../home/jp/proyectos/kimun-plugins/kimun-plugin-graphui/packages/graphui/{onto,cli}`.
Binary: the published `kimun-2.0.0-alpha.2-linux-amd64` (no `bb` needed).

```
kimun pkg check   -> exit 0 | {:ok true, :by-origin {:bundled 21, :project 0, :locked 2}, findings []}
kimun graphui snapshot --format json
                  -> exit 0 | {:ok true, "command" "graphui snapshot"}
                     5 nodes, 4 edges
                     metadata {"snapshot_version" "kimun-graphui-1",
                               "graph_source" "/tmp/graphui-host",
                               "counts" {"nodes" 5, "edges" 4}}
```

Nodes: `term:app/api` (label `api`, type `term`), `term:app/db`, `term:app/worker`,
`term:docs/architecture`, `lit:"API surface"` (label `API surface`, type `literal`).
Edges: the fixture's four propositions, e.g. `term:app/api -app/owns-> term:app/db`,
`term:app/api -app/titled-> lit:"API surface"`. No `position` key on any node (checked by
walking the parsed JSON).

## Decisions taken (coordinator's, implemented)

- The plugin defines **its own** contract, `snapshot_version: "kimun-graphui-1"`.
- Plugin-side rename: `node_type` (from the kind of canonical name), `relation_type` (from
  the predicate). The id keeps the project's canonical name, so a UI can join back.
- `position` is **omitted**, never faked as an origin.

## One deviation, with evidence

`snapshot_created_at` is **not emitted**. The Ring 4 sandbox has no clock — declarations and
governed commands run under `sci` with `:classes {:allow []}`
(`src/kimun/lib/session/session.cljc:785`), so `java.time.Instant/now`,
`java.util.Date.` and `System/currentTimeMillis` are all unresolvable from a command
(probed: `Unable to resolve symbol: java.time.Instant/now`), and a governed group cannot
take an option of its own (`kimun graphui snapshot --created-at …` →
`org.babashka/cli: Unknown option: --created-at`). The relation
`graphui.onto/snapshot-created-at` is declared so a host can record it; the command refuses
to read a clock it does not have. README states this.

No kernel change was needed: `d-q` over `:prop/*` is the same read path the deskops Ring 4
commands use (`packages/deskops/cli/src/deskops/cli.clj:103`).

---

# Python wrapper: the plugin, driven through `kimun.cli`

`python/tests/test_graphui_plugin.py` (93 lines, stdlib only) mounts the plugin the way a
host does — a temp project whose `kimun.lock.edn` pins `graphui/onto` and `graphui/cli` by a
relative path that escapes the host root — and drives it through the wrapper
(`kimun.cli.run`), so the test covers both the plugin and the envelope contract.

Double-gated, and skipped for either reason:

- `KIMUN_BIN` must name an executable (the same `real` marker as `test_real_binary.py`,
  applied by `python/tests/conftest.py`);
- the sibling repo `/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui` must exist — the
  fixture builds the host from its two packages, so nothing is vendored here.

`KIMUN_POD` is inherited, never guessed.

Three tests: `pkg check` resolves the plugin from the lock (`by-origin.locked == 2`,
`findings == []`); `graphui snapshot` emits `snapshot_version: kimun-graphui-1` with
`term:app/api` (type `term`, label `api`) and the two fixture edges
(`app/owns → term:app/db`, `app/calls → term:app/worker`), counts `{nodes 3, edges 2}`; and no
node carries a `position` (compared by key, since an edge's `proposition` key is not one).

| mode | command | result |
|---|---|---|
| A | `python3 -m pytest python/tests/test_graphui_plugin.py -q` | **3 skipped** |
| B | `KIMUN_BIN=…/kimun-2.0.0-alpha.2-linux-amd64/bin/kimun KIMUN_POD=… python3 -m pytest …` | **3 passed** |
| whole suite, A | `python3 -m pytest python/tests -q` | **39 passed, 10 skipped** |

Log: `test-python.log`.

Two expectations were wrong on the first run and the test now pins the truth: the fixture has
**3** distinct subjects (not 4 nodes), and "position" must be compared as a key — the edge
metadata key `proposition` contains the substring.
