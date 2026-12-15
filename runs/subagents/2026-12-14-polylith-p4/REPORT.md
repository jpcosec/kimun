# Polylith conversion — phase 4: integrate poly-convert into main REPORT

Worktree `/mnt/ssd/wt/kimun-poly`, branch `poly-convert` (from `30268b5f`). `/mnt/ssd/proyectos/kimun`
never touched. Evidence in this directory. Gates ran with `KIMUN_POD` = main checkout pod and
`KIMUN_SEMANTIC_PYTHON` = main checkout semantic venv python, every `bb`/`bin/kimun` through
`flock /tmp/kimun-bb.lock` + `memcap 3`. JVM used only for `poly` (and `java` was not needed: the
bb-built jar is run with `bb -jar`, as in phase 3).

## 1. Merge origin/main → poly-convert (`6065d035`)

`git fetch origin`: main had gained exactly **1 commit** since the merge-base `d6b0dd2b`:
`90722a97 feat(polylith): migrate code lib to component code behind kimun.code.interface`
(single-interface style; `components/code` + callers markdown/languages/analysis/yaml).

Verified first that `90722a97` carries **no behaviour change** relative to poly-convert's own
`code` migration (phase 2): diffing ours vs theirs for `code/{anchors,cli,grammars}` and both
code tests shows only (a) the ns rename `kimun.lib.code.* → kimun.code.*`, identical on both
sides, (b) caller rewrites to the single `kimun.code.interface` (theirs) vs the sub-interfaces
`kimun.code.interface.{anchors,cli}` (ours), and (c) main's new `interface.cljc` (127 lines,
explicit delegating wrappers) + `interface_test.cljc`. Test bodies are identical apart from
`ca`/`g`/`cli` aliases pointing at interface vs impl.

13 conflicted files, resolved in favour of poly-convert's layout (phase-3 precedent for
typing/links/notation):

- `bb.edn`, `deps.edn`, `scripts/check_coverage.clj`: took ours (superset paths; ours
  `check_coverage` already classifies `code`/`typing`/`notation`/`links` as `lib.*` via its
  component sets). Ours restored byte-identical, so they drop out of the merge diff.
- Callers `analysis/ast_compact`, `languages/{doc,languages}`, `markdown/tables`,
  `yaml/anchors`, impl `code/anchors`, code tests `anchors_test`/`cli_test`,
  `components/code/deps.edn` (whitespace-only add/add): took ours — sub-interface requires
  (`kimun.code.interface.anchors/cli`, `kimun.{base,ports,trees}.interface.*`). Main's versions
  required retired `kimun.kernel.*`/`kimun.lib.*` namespaces that do not exist here.
- `scripts/check_rings.clj`: took ours **plus the union** of main's
  `component-prefixes` additions `"typing" "notation" "code"` (ours had links/yaml/scxml/
  clojure; `libs` already contained typing/notation/code, so `module-of` resolves them and the
  prefix now maps to the real components instead of falling back to `kimun.lib.*.`).
- Kept from main, alongside the sub-interfaces: `components/code/src/kimun/code/interface.cljc`
  and its `interface_test.cljc` (same coexistence as typing/links/notation single interfaces),
  its `runs/subagents/2026-12-14-polylith-code/` evidence, and the auto-merged docstring/path
  touch-ups in `anchoring/declared`, `declare/reading`, `code/{cli,grammars}`,
  `docs/v2/06-superficies-y-cli.md`, `docs/v2/17-estandares.md`. Two docstring lines in the
  kept/new files repointed to current names (`code/anchors`: `kimun.lib.code.grammars` →
  `kimun.code.grammars`, from main; `code/interface`: `kimun.kernel.trees.language` →
  `kimun.trees.interface.language`).

No duplicate component dirs (29 components, one `code`), no `src/` (removed in phase 3, still
absent), merge diff vs `30268b5f` is exactly 21 files (the interface+test, 5 docstring lines,
`check_rings` union, docs, main's evidence dir).

Stale-reference grep (`grep-checks.txt`): `[kimun.(lib|kernel|face).` in require position over
`components/ bases/ test/` yields one hit — a string fixture in
`components/clojure/test/kimun/clojure/anchors_test.cljc:184`, byte-identical at pre-merge
`30268b5f` (a data string that is *sample code being parsed*, per the code-only rule).
`scripts/poly_move.clj:29` carries the other pre-existing hit (a comment). Docstring prose and
`lint_test`'s synthetic legacy-namespace fixtures (which `check_rings` deliberately still
recognises) are likewise pre-existing and untouched — identical in kind and count to phase 3.

## 2. Gates

- `poly check` OK for workspace, `project:kimun`, `project:development`; `poly info`:
  2 projects, 29 interfaces, 3 bases, 29 components (`poly-check*.txt`, `poly-info.txt`).
- `flock bb lint` ok: **277 files** (276 + kept `code/interface.cljc`), 27 packages (`lint.txt`).
- `flock bb test` FULL (`full-test.txt`): ran under machine load ~19 and was cut by the 1800 s
  tool timeout while testing `kimun.views.graph-test`, after **170 completed namespaces,
  935 tests, 8116 assertions, 0 failures, 1 error** — the single error is the known
  `declare.resolve-test` schema.clj 10000 ms timeout (`:declare/timeout`, expected at load).
  The 5 namespaces after `views.graph-test` (`views×3`, `wittgenstein-manifest`, `yaml.interface`)
  were then run targeted: **26 tests, 862 assertions, 0/0** (`full-test-remaining.txt`).
  Standalone rerun of the known-timeout namespaces (`baseline-rerun.txt`): `kimun.declare.resolve-test`
  2/35, `kimun.rdf.canon-test` 3/29, `kimun.formal-bridge-test` 1/5 all pass (the substring filter
  also matched `kimun.base.canon-test` and `kimun.pkg.resolver-test`; totals 5 ns, 24 tests,
  147 assertions, 0/0). New `kimun.code.interface-test` (2/16) passes inside the full run.
- `flock bb oracle` ok: 14 rows, 0 mismatches (`oracle.txt`).
- `flock bb lean` ok: Build completed (16 jobs) (`lean.txt`).
- `bin/kimun include check` (via flock+memcap) ok:true, all findings 0 (`include-check.txt`).
- `bb jar` built at git sha `6065d035` (`jar.txt`); `bb -jar target/kimun.jar include check`
  ok:true, all findings 0 (`jar-include-check.txt`).
- `scripts/tour_mutation.sh` (flock-wrapped, default `bin/kimun`): TOUR OK (`tour.txt`).
- Python (`KIMUN_BIN=bin/kimun`, main-checkout semantic venv, flock-wrapped):
  **86 passed, 3 skipped** (`python.txt`).

Accepted failures: only the known resolve/canon schema.clj 10000 ms timeouts under full-suite
load, shown passing standalone above. No other failure or error in any gate.

## 3. Integration into main

After this evidence commit (made before any push, per brief): re-fetch, confirm `origin/main`
still at `90722a97` (fast-forward base), `git push origin poly-convert` then
`git push origin poly-convert:main` (fast-forward), then delete the remote `poly-convert`
branch. Final main sha = this evidence commit, on top of merge `6065d035` (verify as
`origin/main` after the push; the literal sha is the last line of the session output).

## Commits (poly-convert)

```
6065d035 merge(polylith): integrate origin/main code single-interface into poly-convert
30268b5f docs(polylith): phase-3 REPORT and final gate evidence
```
