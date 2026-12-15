# Polylith conversion — phase 3 (ops, face bases, projects, cleanup) REPORT

Branch `poly-convert`, worktree `/mnt/ssd/wt/kimun-poly`. Evidence files in this directory (`ops-*`, `face-*`, `final-*`). Gates ran with `KIMUN_POD` = main checkout pod and `KIMUN_SEMANTIC_PYTHON` = main checkout semantic venv (worktree has no `adapters/semantic/.venv`), every `bb` through `flock /tmp/kimun-bb.lock`. JVM used only for `poly`.

## 0. Phase-2 REPORT + sync with origin/main

Phase-2 REPORT was present and complete (`952a3b74`); nothing to reconstruct. `git fetch` + merge `origin/main` (`1b5e5016`): main had gained 3 commits (`dbb3cc8c` typing, `b4ec0727` links, `d6b0dd2b` notation — single-`interface` migrations, subsets of phases 1–2). 20 conflicted files (bb.edn/deps.edn/check_rings/check_coverage unions and the same require lines rewritten on both sides). Resolved taking poly-convert versions (sub-interface rewrites are a superset of main's mappings — the phase-2 precedent for scxml/clojure); main's auto-merged docstring touch-ups kept, and main's single `kimun.{typing,links,notation}.interface` re-export namespaces + their interface tests + report evidence kept alongside the sub-interfaces. One stale require survived the merge and was fixed in `69396fc2` (main's typing interface-test required retired `kimun.kernel.ports.default` → `kimun.ports.interface.default`; it killed the full suite at load).

## 1. ops → `components/ops` (`4eea368e`)

`poly_move src/kimun/ops ops`: 23 src files, 16 test files moved; impl keeps `kimun.ops.*` (ns unchanged, as briefed). 15 interface sub-namespaces (~95 wrapped vars, 1 value alias `kimun.ops.include/include-file`, no macros, no dynamic vars in the generated set), 158 code rewrites outside (face, other components' tests, `kimun/packages` samples, root tests). Colliding names (`kimun.ops.models/pkg/declare`) stay inside `ops` behind `kimun.ops.interface.*`. Evidence: `ops-move.txt`.

Hand fixes the scan could not see (in the ops commit):
- **session** gained `with-shape-violations-fn` (impl + interface wrapper) so `ops.sdk` binds `*shape-violations-fn*` through the interface: as a brick, poly check flagged the direct impl require (`Error 101`) that phase 2 had documented as an exception when `ops` still lived in `src/`.
- `kimun.ops.plugins/has-project-sources?` was `defn-` but used by cli resident: made public + interface wrapper. `kimun.ops.interface.plugins/spec` value alias added (main-test resolves it dynamically via `requiring-resolve` with a constructed symbol; scan cannot see it — without it, NPE in specs-sync test).
- `check_rings`/`check_coverage`: reverted poly_move's wrong-layer registration of `ops` as a kernel component (script keyed layer off `src/kimun/ops` segments); `module-of` already maps `kimun.ops.*` → `[:ops]`.

Gate: poly check OK; `bb lint` ok; targeted `kimun.ops.*` + `kimun.face.cli.main-test` = 107 tests / 1038 pass / 0 fail / 0 error (`ops-test.txt`); oracle 14/0.

## 2. face → bases + shared components (`81cae442`)

Decision on mcp (from the code): `kimun.face.cli.commands.mcp` **is** the MCP entry — its `dispatch`/`serve!` run the stdio loop and call `handle-line` with the injected `run`/`version`; `kimun.face.mcp` alone is the pure handler with no entry point. Both go to `bases/mcp` (`kimun.mcp.mcp` + `kimun.mcp.command`). By the same reasoning `kimun.face.cli.commands.serve` is the HTTP entry (it starts `http/core`), so it goes to `bases/http` as `kimun.http.serve`. Bases expose no interface and cannot depend on each other: cli main reaches both by lazy-call on quoted symbols with `run` (and version) injected — the pre-existing injection, unchanged; poly check/lint do not count quoted symbols as dependencies, and the projects put all bases on one classpath.

- `bases/cli` (`kimun.cli.*`): main, commands, repl, resident, client, args, specs, errors, code-mode-worker + most cli tests.
- `bases/http` (`kimun.http.*`): core/routes/views/guard + serve command + http tests/support.
- `bases/mcp` (`kimun.mcp.*`): pure handler + stdio command + mcp test (its process test drives `bin/kimun mcp` end-to-end).
- Shared pieces used by >1 base → components behind interfaces: `errors` (`kimun.errors.*`, was `face.errors`; cli+http), `code-mode` (`kimun.code-mode.*`, was `face.code-mode`; hyphen component uses `code_mode/` dirs for file mapping), `out` (`kimun.out.*`, was `face.cli.out`; cli commands + http serve + mcp command).
- Rewrites (code only, docstrings keep old names per phase precedent): 106 files — other components' tests driving the CLI, ops tests using http support/main, root tests, `kimun/packages` samples (via ops). Code strings updated: `-m kimun.cli.main/resident/code-mode-worker`. Hardcoded jar classpaths regenerated over `resources`+bases+components (`bb.edn`, bundle_repl/release tests, session multiprocess fixture, code/client classpath fallbacks). `sldb/cli` + `sldb/migrate` `pkg.edn` sha256 recomputed (ops-move rewrites changed their entries).
- Config: `bb.edn`/`deps.edn` paths (bases added, `src` dropped from bb paths, root deps `:paths []`), `bin/kimun`(+`.cmd`) → `kimun.cli.main`, jar main `kimun.cli.main`, `check_rings` (cli/http/mcp/errors/out/code-mode → `:face` layer with per-base external-libs; legacy `kimun.face./kernel./lib.` prefixes still recognised; default roots = components+bases), `check_coverage` (bases src/test, face ring), `kimun/architecture.clj` + self-index test (bases reading, `kimun.cli.main`), `lint_test` real-tree over default roots, `errors_exit_test` scans `components`+`bases` `/src/` trees. Lean bridge comment in `Incremental.lean` repointed to the moved ops test (`40d60116`).

Gate: poly check OK; lint ok (276 files); targeted cli suite 45 ns green after sha fixes (`face-cli-test.txt` final rerun in `final-full-test.txt`); oracle 14/0.

## 3. Projects

`projects/kimun/deps.edn` assembles the 3 bases + all 29 components (the published bundle; `bb jar` classpath = `resources` + bases/components src, main `kimun.cli.main`). Root `development` project kept (bb.edn `:paths`, deps.edn `:dev`/`:test`). `poly check` passes for the workspace and per-project (`project:kimun`, `project:development` both OK; `final-poly-check*.txt`). `poly info`: 2 projects, 29 interfaces, 3 bases, 29 components (`final-poly-info.txt`).

## 4. Cleanup

`src/` held no kimun namespaces after §1–2 and was removed; `"src"` removed from `bb.edn` `:paths` and root `deps.edn` `:paths` (now `[]`). `scripts/release.clj` needed no path changes (it rebuilds via `bb jar`; its only hardcoded src path is the ports datalevin version read, already component-relative). `.github/workflows/*` carry no src paths or path filters (sparse checkout is `pods/` only) — nothing to update. `kimun.include.edn` lists no src paths. `scripts/poly_move.clj` jar classpath now includes `bases/*/src`.

## 5. Docs (`aed995ac`)

`docs/v2/03` §1 rewritten (layers → components/bases, interface rule, kernel < lib < ops < face on bricks); README Layout; AGENTS.md lint line; `docs/v2/08` (`bb cli`/`bb jar`/`bb coverage` rows + jar-from-`projects/kimun` note); new `docs/v2/19-polylith.md` (real model: components with interfaces, bases, projects, poly JVM-only structural check, Babashka gate, `poly_move.clj`, serve/mcp entry placement, dynamic-var `with-*` rule), registered in `docs/v2/README.md`.

## 6. Final gates (`final-*`)

- `poly check` OK (workspace + `project:kimun` + `project:development`); `poly info` recorded (2 projects, 29 interfaces, 3 bases, 29 components).
- `bb lint` ok: 276 files, 27 packages; versions ok.
- FULL `bb test` (`final-full-test.txt`): **955 tests, 8965 pass, 3 fail, 1 error, 170 namespaces** — all four are the brief's known baseline, not chased: `declare.resolve-test` ×2 (expected `:declare/ambiguous-name`, got `:declare/timeout` under load) and `rdf.canon-test` (schema.clj 10000 ms declare timeout); standalone rerun of resolve+canon+formal-bridge = **6/69/0/0** (`final-baseline-rerun.txt`). The third full-suite failure (formal_bridge stale moved-test path) was ours and is fixed in `40d60116` (verified in that rerun).
- `bb oracle` 14 rows 0 mismatches. `bb lean` ok (16 jobs).
- `bin/kimun include check` ok:true, all findings 0. `bb jar` built (git sha `40d60116`) and the built jar's `include check` ok:true (`final-jar-include-check.txt`).
- `scripts/tour_mutation.sh` with `bin/kimun`: TOUR OK.
- `python -m pytest python/tests` with `KIMUN_BIN=bin/kimun` (main-checkout semantic venv): **86 passed, 3 skipped**.
- `bb coverage`: 276/276 namespaces covered (100%), face 33/33, ops 38/38 (`final-coverage.txt`).

## Commits (poly-convert)

```
40d60116 fix(polylith): lean bridge names moved ops test path
69396fc2 fix(polylith): main-added typing interface test requires ports interface
aed995ac docs(polylith): document components/bases/projects model (19-polylith)
81cae442 feat(polylith): move face to bases cli/http/mcp + components errors/code-mode/out
4eea368e feat(polylith): move ops to components/ops behind kimun.ops.interface.*
1b5e5016 merge(polylith): sync origin/main typing/links/notation into poly-convert
```
