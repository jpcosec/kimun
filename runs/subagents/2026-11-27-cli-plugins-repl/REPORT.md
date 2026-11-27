# REPORT — T4: Declarative Plugin CLI, Live S-Expr REPL, Graph over Propositions, Orphan Detection, MCP & HTTP (2026-11-27)

Worktree: `/tmp/kimun-t4-plugins-cli-wt` (fast-forward merged onto `main`).

## Files Created / Modified

- `src/kimun/plugins/graph_db.cljc` (Ring 3) & `src/kimun/graph/store.cljc`, `src/kimun/cli/commands/graph.cljc`:
  - `propositions->graph` & `db->graph` projecting propositions and `:type-bindings` onto `kimun.graph.model`; `gs/node-id` resolves literal node IDs directly before `sldb://document/` fallback.
  - `graph --declarations` (and automatic declaration-graph fallback when storeless with `kimun/*.clj`), verified with `0` cycles over Kimun's own `kimun/architecture.clj`.
- `src/kimun/surface/propositions.cljc` & `src/kimun/cli/commands/declare.cljc`:
  - `declare about --proposition ID [FILE...]` returns the target proposition record and 1-level referencing propositions; rejects combining `--proposition` with `--exact` or `--path`.
  - Orphan generated-file detection in `declare generate [--check]`: tracks prior recipes from git `HEAD` and `.kimun/generated-manifest.edn` (written only when `.kimun/` store dir exists), reporting `:status :orphan` and `:orphans` without auto-deleting (`declare/generated-differs` exit 3 on `--check`).
- `src/kimun/plugins/core_plugins.cljc` (Ring 3), `src/kimun/cli/repl.cljc` (Ring 4), `src/kimun/cli/main.cljc` (Ring 4):
  - Declarative `base-plugins` catalog + `open-project-session` loading governed declarations/plugins (`kimun/**/*.clj`), `(reading ...)` facts, and automatically using the Datalevin pod (`:auto`) or LMDB (`.kimun/datalevin`) with fallback to Ring 0 in-memory Datalog.
  - Implemented `eval` / direct `'(...)'`, persistent stdin `repl`, `plugins list|show`, `types list|check|compact`, and governed project plugin dispatch (`dispatch-governed`, short-circuiting unknown tokens in lightweight metadata pass before full session/Datalevin initialization).
- `src/kimun/surface/declare.cljc` & `src/kimun/engine/session.cljc`:
  - Read-only query stubs & macros (`q`, `d-q`, `d-pull`, `summary`, `types`, `plugins`, etc.) excluded from helper exports (`vocabulary-symbols`) so governed plugins using queries inside `(def-command ...)` validate cleanly under `declare read`.
  - Added `:post-source-ops` in `session/open` so `(reading ...)` facts batch-sync to Datalevin in one transaction.
- `src/kimun/surface/mcp.cljc`, `src/kimun/cli/commands/mcp.cljc`, `src/kimun/surface/http/routes.cljc`, `src/kimun/surface/http/views.cljc`:
  - Added `kimun_eval`, `kimun_plugins_list`, `kimun_types_check`, `"proposition"` on `kimun_declare_about`, and dynamic `:extra-tools` for governed `:mcp` plugin commands; updated `test/kimun/cli/mcp_test.cljc` (`17` base tools).
  - Added HTTP routes `GET /plugins`, `GET /types/check`, `GET /db/summary`, `POST /db/query`, and updated `views/run-command` to insert `--store` / `--format` before any `--` terminator.
- New test suites:
  - `test/kimun/plugins/graph_db_test.cljc`
  - `test/kimun/plugins/generate_orphans_test.cljc`
  - `test/kimun/cli/repl_plugins_test.cljc`

## Validation Evidence (`runs/subagents/2026-11-27-cli-plugins-repl/`)

- `lint.txt` (`bb lint`): `rings and docstrings ok: 129 files` (exit 0)
- `oracle.txt` (`bb oracle`): `9 rows, 0 mismatches` (exit 0)
- `include-check.txt` (`./bin/kimun include check --format text`): `ok: true`, all findings `0` (exit 0)
- `directed.txt` (28 targeted & neighbor namespaces): `SUMMARY: {:test 195, :pass 1807, :fail 0, :error 0, :namespaces 28}` (exit 0)
