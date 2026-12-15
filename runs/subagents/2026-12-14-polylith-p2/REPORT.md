# Polylith conversion — phase 2 (lib/*) REPORT

Branch `poly-convert`, worktree `/mnt/ssd/wt/kimun-poly`. Order applied: scxml, links, notation, clojure, code, typing, analysis, views, languages, pkg, models, rdf, markdown, session, declare (yaml already done in the pilot). One commit per module after its gate (`poly check` + `flock bb lint` + `flock bb test <component tests + kimun.face.cli.main-test>` + `flock bb oracle`); script fixes committed separately when a module exposed a new pattern. Evidence per module: `<mod>-move.txt`, `<mod>-poly-check.txt`, `<mod>-lint.txt`, `<mod>-test.txt`, `<mod>-oracle.txt` in this directory. Gates ran with `KIMUN_POD` = main checkout pod and `KIMUN_SEMANTIC_PYTHON` = main checkout semantic venv (the worktree has no `adapters/semantic/.venv`).

## 00a. `components/kernel-base/`

Deleted. It was an untracked stray scaffold (`deps.edn` + `resources/.keep`, no `src/`), referenced nowhere (no matches in `workspace.edn`/`bb.edn`/`deps.edn`/`projects/`/component deps), and `poly info` at phase 1 listed 10 components without it. Poly does not need it.

## 00. Phase-1 REPORT

Was missing. Written first (commit 5c60ee86) from the evidence files in `runs/subagents/2026-12-14-polylith-p1/` and `git log`, committed and pushed (`poly-convert` had never been pushed) before the sync merge.

## 0. Sync with origin/main

`git fetch` + merge `origin/main` (f5042eaf). Main had gained exactly two commits, both Polylith lib migrations done by another session: `d12c0797` scxml and `7654037a` clojure (single `kimun.<comp>.interface` pattern, different from poly_move sub-interfaces; kept as-is, see below). Conflicts (9 files: bb.edn, deps.edn, check_coverage, authoring, generate, languages/doc, typing, clojure anchors_test, scxml machine_test) all came from both sides rewriting the same require lines (phase 1: kernel component refs; main: clojure/scxml refs). Resolved by taking the HEAD block and re-applying main's lib mappings (`kimun.lib.clojure.anchors->kimun.clojure.interface`, `kimun.lib.scxml.machine->kimun.scxml.interface`) inside it — i.e. re-applying both rewrites rather than hand-merging semantics; bb.edn/deps.edn/check_coverage unions of both sides' component entries (coverage gained a `lib-components` set). No hand-written code beyond that union.

## Script fixes exposed by lib modules (each committed separately)

- `34f805b5` layer-aware poly_move: lib registers in `component-prefixes`/`lib-components` (not kernel maps), versions.clj path uses the layer, sibling `<module>.cljc` (languages) moves with its dir and gets sub = module name.
- `829f0b7c` old-prefix drops the `src` segment (external-libs entry was never copied for any module: `src.kimun.lib.links` never matches `"kimun.lib.links."` — phase-1 kernel entries must have been added by another path) and collision rule was inverted (re-running on a moved module produced `lib-links`).
- `772b2a1f` interface file names convert `-` to `_` (notation `spec-export` -> `spec_export.cljc`; bb locates by underscore).
- `4ed13dbb` candidates include `test/fixtures/**/*.clj` (session multiprocess driver).
- `ae984b78` candidates include `kimun/packages/**/*.cljc` (samples loaded by code/sldb package tests).

## Per module

| module | moved src/test | interface subs (wrapped vars) | macros | dynamic vars | value/protocol aliases | rewrites | targeted gate |
|---|---|---|---|---|---|---|---|
| scxml | (on main) | single kimun.scxml.interface | — | — | — | — | see note |
| links | see links-move.txt | 2 subs, ~2 wrapped: kimun.links.interface.core, kimun.links.interface.recovery | none | none | none | 22 | {:test 29, :pass 415, :fail 0, :error 0, :namespaces 2} (poly OK, lint ok, oracle 14/0) |
| notation | see notation-move.txt | 3 subs, ~10 wrapped: kimun.notation.interface.notation, kimun.notation.interface.spec-export, kimun.notation.interface.spec-read | none | none | kimun.notation.spec-export/projection-descriptor::value | 15 | {:test 30, :pass 524, :fail 0, :error 0, :namespaces 3} (poly OK, lint ok, oracle 14/0) |
| clojure | (on main) | single kimun.clojure.interface | — | — | — | — | see note |
| code | see code-move.txt | 2 subs, ~10 wrapped: kimun.code.interface.anchors, kimun.code.interface.cli | none | none | kimun.code.anchors/languages::value | 17 | {:test 39, :pass 576, :fail 0, :error 0, :namespaces 8} (poly OK, lint ok, oracle 14/0) |
| typing | see typing-move.txt | 2 subs, ~3 wrapped: kimun.typing.interface.members, kimun.typing.interface.typing | none | none | none | 11 | {:test 18, :pass 371, :fail 0, :error 0, :namespaces 2} (poly OK, lint ok, oracle 14/0) |
| analysis | see analysis-move.txt | 4 subs, ~15 wrapped: kimun.analysis.interface.analysis, kimun.analysis.interface.ast-compact, kimun.analysis.interface.io, kimun.analysis.interface.search | none | none | kimun.analysis.io/projection-descriptor::value | 26 | {:test 53, :pass 509, :fail 0, :error 0, :namespaces 6} (poly OK, lint ok, oracle 14/0) |
| views | see views-move.txt | 4 subs, ~24 wrapped: kimun.views.interface.graph, kimun.views.interface.model, kimun.views.interface.traversal, kimun.views.interface.views | none | none | kimun.views.views/projection-descriptor::value | 30 | {:test 35, :pass 458, :fail 0, :error 0, :namespaces 4} (poly OK, lint ok, oracle 14/0) |
| languages | see languages-move.txt | 2 subs, ~2 wrapped: kimun.languages.interface.doc, kimun.languages.interface.languages | none | none | kimun.languages.languages/default::value | 20 | {:test 32, :pass 486, :fail 0, :error 0, :namespaces 3} (poly OK, lint ok, oracle 14/0) |
| pkg | see pkg-move.txt | 4 subs, ~9 wrapped: kimun.pkg.interface.contracts, kimun.pkg.interface.manifest, kimun.pkg.interface.resolver, kimun.pkg.interface.scaffold | none | none | kimun.pkg.contracts/DerivedEngine::protocol kimun.pkg.manifest/valid-rings::value | 39 | {:test 51, :pass 578, :fail 0, :error 0, :namespaces 9} (poly OK, lint ok, oracle 14/0) |
| models | see models-move.txt | 8 subs, ~22 wrapped: kimun.models.interface.descriptor, kimun.models.interface.edit, kimun.models.interface.extract, kimun.models.interface.payload, kimun.models.interface.projection, kimun.models.interface.render, kimun.models.interface.subgraph, kimun.models.interface.validate | none | none | none | 102 | {:test 150, :pass 1319, :fail 0, :error 0, :namespaces 19} (poly OK, lint ok, oracle 14/0) |
| rdf | see rdf-move.txt | 8 subs, ~18 wrapped: kimun.rdf.interface.engine, kimun.rdf.interface.overlaps, kimun.rdf.interface.process, kimun.rdf.interface.reason, kimun.rdf.interface.shapes, kimun.rdf.interface.sparql, kimun.rdf.interface.turtle, kimun.rdf.interface.vocab | none | none | kimun.rdf.reason/grammar-prefixes::value | 80 | {:test 55, :pass 740, :fail 0, :error 0, :namespaces 11} (poly OK, lint ok, oracle 14/0) |
| markdown | see markdown-move.txt | 7 subs, ~18 wrapped: kimun.markdown.interface.anchors, kimun.markdown.interface.ast, kimun.markdown.interface.blocks, kimun.markdown.interface.cst-ast, kimun.markdown.interface.lines, kimun.markdown.interface.render, kimun.markdown.interface.tables | none | none | kimun.markdown.anchors/language::value kimun.markdown.tables/language::value | 62 | {:test 47, :pass 677, :fail 0, :error 0, :namespaces 7} (poly OK, lint ok, oracle 14/0) |
| session | see session-move.txt | 3 subs, ~28 wrapped: kimun.session.interface.engine, kimun.session.interface.repl, kimun.session.interface.session | none | kimun.session.session/*shape-violations-fn* | kimun.session.engine/EngineStore::protocol kimun.session.repl/help-entries::value | 61 | {:test 33, :pass 503, :fail 0, :error 0, :namespaces 5} (poly OK, lint ok, oracle 14/0) |
| declare | see declare-move.txt | 11 subs, ~73 wrapped: kimun.declare.interface.amend, kimun.declare.interface.authoring, kimun.declare.interface.declare, kimun.declare.interface.gate, kimun.declare.interface.generate, kimun.declare.interface.include, kimun.declare.interface.propagate, kimun.declare.interface.propositions, kimun.declare.interface.reading, kimun.declare.interface.reading-cache, kimun.declare.interface.resolve | none | none | kimun.declare.declare/eval-cache*::value kimun.declare.gate/canonical-relations::value kimun.declare.gate/denied-symbols::value kimun.declare.gate/no-local-macro-syms::value kimun.declare.gate/vocabulary-symbols::value kimun.declare.reading/doc-of::value | 123 | {:test 161, :pass 1519, :fail 0, :error 1, :namespaces 25} (poly OK, lint ok, oracle 14/0) |

- **scxml**: Already migrated on origin/main (d12c0797) before the sync merge; single `kimun.scxml.interface` kept. poly_move already-moved no-op verified. Gate evidence: runs/subagents/2026-12-14-polylith-scxml/ on main + full suite here.
- **notation**: Interface file names needed hyphen->underscore fix (spec-export.cljc -> spec_export.cljc); script fixed 772b2a1f.
- **clojure**: Already migrated on origin/main (7654037a); single `kimun.clojure.interface` kept. poly_move already-moved no-op verified. Gate evidence: runs/subagents/2026-12-14-polylith-clojure/ on main + full suite here.
- **code**: grammars.cljc has no interface (no external use).
- **analysis**: query.cljc has no interface (internal/test only).
- **languages**: Dir + sibling languages.cljc = one component (impl kimun.languages.languages, interface.*.languages). No own tests; gated via anchoring tests. test/.keep added so poly deps paths exist.
- **pkg**: 6 code-string rewrites (scaffold templates). Interface contracts hand-extended with scaffold-only vars (verify-ring1-package, verify-ring3-projection, verify-ring4-face, ring3-envelope, make-datalog-engine) + sync! for the multiprocess fixture: usage scan cannot see vars inside string templates.
- **models**: First gate run failed 4 SHACL assertions: worktree lacks adapters/semantic/.venv, shape-res nil -> conforms true. Environmental: KIMUN_SEMANTIC_PYTHON pointed at main checkout venv, rerun green.
- **rdf**: process/repo-root hand-fixed: resource path kimun/rdf/process.cljc + walk up to adapters/semantic. golden-session.trig fixture moved with tests + path updated.
- **session**: Dynamic var *shape-violations-fn*: interface alias removed; ops/sdk binds impl var directly (documented exception in code, poly check OK). Protocol-method wrappers contracts/sync! (pkg) and engine/query-engine added for multiprocess fixture. Fixture classpath regenerated (twice: at session time and after declare).
- **declare**: Dynamic vars *observer*/*sink* have no external use (not wrapped). Targeted gate: 1 ERROR = known baseline resolve timeout (brief 000), passes standalone (declare-baseline-rerun.txt).

Wrapped-var lists, rewritten files and alias reports are verbatim in each `<mod>-move.txt`. No module exposed macros used externally (all `:macros []`). Dynamic vars: session `*shape-violations-fn*` (handled above), declare `*observer*`/`*sink*` (no external use).

## Post-move fixes beyond poly_move output

- pkg interface/contracts: +5 scaffold-template wrappers, +`sync!` protocol-method wrapper (see pkg note).
- session interface/engine: +`query-engine` protocol-method wrapper; ops/sdk binds impl dynamic var (see session note).
- models interface/projection: +`project-document` wrapper (used only by kimun/packages samples).
- rdf process/repo-root: resource path + walk-up to `adapters/semantic` (see rdf note); golden-session.trig fixture moved.
- kimun/packages samples: requires rewritten to interfaces (8 files) + sldb cli/docs `pkg.edn` sha256 recomputed (4d13f8e5). Without this the full suite dies at load in code-packages-test.
- Hardcoded jar classpaths in bundle_repl_test, release_test and session engine_multiprocess_test regenerated to all 25 components (952a3b74). bb.edn's jar classpath was already maintained by poly_move.

## Final gates

- FULL1 (`full-test.txt`): 950 tests, 8901 pass, 11 fail, 2 error, 167 ns — failures: bundle_repl (5F+1E, stale jar classpath), session multiprocess (6F, stale fixture classpath pre-declare), declare.resolve baseline ERROR (known, brief 000). All ours fixed (952a3b74) and verified standalone: bundle+release 6/95/0/0, multiprocess 2/7/0/0.
- FULL2 (`full-test2.txt`, after 952a3b74): **950 tests, 8945 pass, 0 fail, 0 error, 167 namespaces** (1431 s) — the known-baseline timeouts in declare.resolve-test and rdf.canon-test also passed inside this run.
- `bb oracle` → 14 rows, 0 mismatches (oracle.txt, and per-module).
- `bin/kimun include check` → ok:true, all findings 0 (include-check.txt).
- `poly check` → OK exit 0 (poly-check.txt). `poly info` → 1 project (development/dev), 25 interfaces, 25 components, 0 bases (poly-info.txt): action analysis anchoring base clojure code declare graph languages links markdown models notation pkg ports projection query rdf scxml session support trees typing views yaml.

## Commits (poly-convert)
```

952a3b74 fix(polylith): hardcoded jar classpaths cover all 25 components
4d13f8e5 fix(polylith): point kimun/packages samples at lib interfaces
ae984b78 fix(polylith): scan kimun/packages samples in poly_move candidates
d12c5a86 feat(polylith): move lib declare to components/declare
75035173 feat(polylith): move lib session to components/session
4ed13dbb fix(polylith): scan test/fixtures .clj in poly_move candidates
22ee7a8c feat(polylith): move lib markdown to components/markdown
80b0d4bf feat(polylith): move lib rdf to components/rdf
29d3f939 feat(polylith): move lib models to components/models
fd350d99 feat(polylith): move lib pkg to components/pkg
73be7e2e feat(polylith): move lib languages to components/languages
1991f6a3 feat(polylith): move lib views to components/views
5c0513ec feat(polylith): move lib analysis to components/analysis
e0e5180b feat(polylith): move lib typing to components/typing
a0079550 feat(polylith): move lib code to components/code
59e8da6f feat(polylith): move lib notation to components/notation
772b2a1f fix(polylith): interface file names convert hyphens to underscores
2b822fef feat(polylith): move lib links to components/links
829f0b7c fix(polylith): old-prefix drops src segment; collision rule not inverted
34f805b5 fix(polylith): make poly_move layer-aware for lib modules and sibling root ns
```

Merge-base sync: f5042eaf (merge origin/main), 5c60ee86 (phase-1 REPORT), 34f805b5 (layer-aware script) before it.
