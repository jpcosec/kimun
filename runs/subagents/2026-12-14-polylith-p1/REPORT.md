# Polylith conversion — phase 1 (kernel/*) REPORT

Branch `poly-convert`, worktree `/mnt/ssd/wt/kimun-poly`, from `72ac3118` ( pilot yaml in 72ac3118). Reconstructed 2026-12-15 for phase 2 from the evidence files in this directory and `git log` (the phase-1 session ended without writing this report).

## Deliverable: `scripts/poly_move.clj`

Deterministic, idempotent bb script (`7db48ee2` + fixes `52e0d98e,a9da1547,cc2ae920,7c1f0d3a,8524c645`): git-mv impl+tests to `components/<name>/`, creates `kimun.<name>.interface.<sub>` delegating wrappers (fn `(defn f [& args] (apply impl/f args))`, macros as delegating macros, values/protocols/records/multimethods as alias defs — reported), rewrites CODE ONLY outside the component (ns forms, FQ symbols, quoted FQ candidates; strings only `[ns` code-template forms), updates `bb.edn` paths/jar classpath, `deps.edn`, `scripts/check_rings.clj`, `scripts/check_coverage.clj`, `scripts/versions.clj`. Name rule: last segment, layer-prefixed on collision.

## Per module

| module (component) | moved src | moved test | interface subs (wrapped vars) | macros | dynamic | value aliases | rewrites | gate: poly check / lint / targeted test / oracle |
|---|---|---|---|---|---|---|---|---|
| base | canon.cljc err.cljc merkle.cljc ref.cljc (commit b9fa305e) | canon_test merkle_test ref_test test_util.cljc | 4 subs (canon err merkle ref), 10 defns | see interface files | see interface files | see interface files | ? (no move.txt) | poly OK / lint ok / {:test 31, :pass 435, :fail 0, :error 0, :namespaces 4} / oracle 14 rows 0 mismatches |
| ports | src/kimun/kernel/ports/contributor.cljc src/kimun/kernel/ports/core.cljc src/kimun/kernel/ports/datalevin.cljc src/kimun/kernel/ports/default.cljc src/kimun/kernel/ports/exec.cljc src/kimun/kernel/ports/git.cljc src/kimun/kernel/ports/hash.cljc src/kimun/kernel/ports/lazy.cljc src/kimun/kernel/ports/seen.cljc src/kimun/kernel/ports/text.cljc src/kimun/kernel/ports/treesitter.cljc src/kimun/kernel/ports/ulid.cljc | test/kimun/kernel/ports/datalevin_test.cljc | 9 subs, 50 wrapped (see ports-move.txt) | none | none | kimun.ports.contributor/Contributor::protocol kimun.ports.default/host::value kimun.ports.exec/Executor::protocol kimun.ports.treesitter/parser-version::value | 169 | poly OK / lint ok / {:test 21, :pass 371, :fail 0, :error 0, :namespaces 2} / oracle 14 rows 0 mismatches |
| graph | src/kimun/kernel/graph/db.cljc src/kimun/kernel/graph/hierarchy.cljc src/kimun/kernel/graph/literal.cljc src/kimun/kernel/graph/types.cljc | test/kimun/kernel/graph/db_test.cljc test/kimun/kernel/graph/literal_test.cljc | 4 subs, 47 wrapped (see graph-move.txt) | none | none | kimun.graph.db/hows::value kimun.graph.hierarchy/calculated-by::value kimun.graph.hierarchy/empty-index::value kimun.graph.hierarchy/subclass-relations::value kimun.graph.literal/datatypes::value kimun.graph.types/relation-kinds::value | 91 | poly OK / lint ok / {:test 30, :pass 606, :fail 0, :error 0, :namespaces 3} / oracle 14 rows 0 mismatches |
| query | src/kimun/kernel/query/datalog.cljc | test/kimun/kernel/query/datalog_test.cljc | 1 subs, 16 wrapped (see query-move.txt) | none | none | kimun.query.datalog/compact-base-schema::value kimun.query.datalog/compact-pull-attrs::value kimun.query.datalog/kimun-schema::value | 13 | poly OK / lint ok / {:test 22, :pass 392, :fail 0, :error 0, :namespaces 2} / oracle 14 rows 0 mismatches |
| trees | src/kimun/kernel/trees/language.cljc | test/kimun/kernel/trees/language_test.cljc | 1 subs, 5 wrapped (see trees-move.txt) | none | none | none | 11 | poly OK / lint ok / {:test 19, :pass 379, :fail 0, :error 0, :namespaces 2} / oracle 14 rows 0 mismatches |
| anchoring | src/kimun/kernel/anchoring/declared.cljc src/kimun/kernel/anchoring/marks.cljc | test/kimun/kernel/anchoring/declared_test.cljc test/kimun/kernel/anchoring/recursive_test.cljc | 2 subs, 5 wrapped (see anchoring-move.txt) | none | none | none | 22 | poly OK / lint ok / {:test 32, :pass 486, :fail 0, :error 0, :namespaces 3} / oracle 14 rows 0 mismatches |
| projection | src/kimun/kernel/projection/merge.cljc src/kimun/kernel/projection/write.cljc | test/kimun/kernel/projection/merge_test.cljc test/kimun/kernel/projection/write_tx_test.cljc | 1 subs, 4 wrapped (see projection-move.txt) | none | none | none | 10 | poly OK / lint ok / {:test 24, :pass 390, :fail 0, :error 0, :namespaces 3} / oracle 14 rows 0 mismatches |
| support | src/kimun/kernel/support/support.cljc | test/kimun/kernel/support/support_test.cljc | 1 subs, 9 wrapped (see support-move.txt) | none | none | none | 9 | poly OK / lint ok / {:test 18, :pass 391, :fail 0, :error 0, :namespaces 2} / oracle 14 rows 0 mismatches |
| action | src/kimun/kernel/action/contributions.cljc src/kimun/kernel/action/hooks.cljc src/kimun/kernel/action/rules.cljc | test/kimun/kernel/action/contributions_test.cljc test/kimun/kernel/action/hooks_test.cljc test/kimun/kernel/action/policy_scope_test.cljc | 3 subs, 24 wrapped (see action-move.txt) | none | none | none | 17 | poly OK / lint ok / {:test 35, :pass 511, :fail 0, :error 0, :namespaces 4} / oracle 14 rows 0 mismatches |

Note: `base-move.txt` is absent from evidence (base was first, before -move.txt capture); counts from git commit `b9fa305e` and `base-test.txt`.
Full wrapped-var lists, rewritten files and macros/dynamic/value-alias reports are verbatim in each `<module>-move.txt`.

## Post-phase-1 fixes (commits bb233874, 477bb9e7)

Adapt sldb package tests, multiprocess fixture and architecture index to components; jar classpaths, release datalevin path, stale-lib-deps scope, sample/ref strings after components. Evidence: fix-targeted (15/69/0/0), fix2-targeted (71/672, 5 fail — superseded), fix3-sdk (17/210/0/0), fix4-bundle (6/76,16F/1E — superseded), fix5-bundle (6/95/0/0), fix6-timeouts (14/89/0/0 — declare.resolve + rdf.canon timeouts passed standalone), fix7-subset (144/1239/0/0, 25 ns).

## Full suite

- `full-test.txt`: 946 tests, 8857 pass, 13 fail, 3 error, 165 ns (pre-fix).
- `full-test2.txt`, `full-test3.txt`: intermediate fix rounds.
- `full-test4.txt` (final): **946 tests, 8924 pass, 0 fail, 0 error, 165 namespaces**.

## Final gates (phase 1)

- `poly check` → OK (poly-check.txt, exit 0).
- `poly info` → 1 project (development/dev), 10 interfaces, 10 components (action anchoring base graph ports projection query support trees yaml), 0 bases (poly-info.txt).
- `bin/kimun include check` → ok:true, all findings 0 (include-check.txt).
- Per-module `bb lint` and `bb oracle` (14 rows, 0 mismatches) green — see *-lint.txt/*-oracle.txt.


```
477bb9e7 jar/release/stale-lib fixes
bb233874 sldb/multiprocess/architecture adaptations
74e3ba26 action; f43aae16 support; 14d3699d projection; bbbac4ec anchoring; a8091aa7 trees; 77d9159d query; 8524c645/7c1f0d3a/cc2ae920 script walk fixes; e21fee8b graph; a9da1547 quoted-alias fix; cc211b64 ports; 52e0d98e external-libs fix; b9fa305e base; 7db48ee2 poly_move script
```

