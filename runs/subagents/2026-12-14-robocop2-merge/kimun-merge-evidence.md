# merge robocop2/main into local main — evidence

worktree: /tmp/kimun-merge (branch merge-robocop2), started at 46d64fac, clean
merge base: e77f39a1; robocop2/main tip: 338fdfab (50 commits); local-ahead ~200
merge commit (local only, NOT pushed): 84871b7644e372ad56c56dfa0d403c373f6d37f3
command: git merge robocop2/main --no-ff -m 'merge: robocop2 kimun (docs/desk sync) into local main'

## conflicts (19 total)

content (11):
- AGENTS.md — union: our 7-item agent index + robocop's "Reading order" / "Direction in one paragraph".
- bb.edn — union: our lint (rings+versions), versions, budget + robocop's test-python task.
- docs/v2/05-estado.md — our 2026-12-12 correction paragraph kept + robocop's dated header line
  ("... salvo §1 y las cifras de suite de §2 (al día 2026-12-14)"); robocop's §2 suite figure (723 tests) auto-merged in.
- docs/v2/06-superficies-y-cli.md (11 hunks) — union of dated notes: robocop 2026-12-14 header note +
  our 2026-12-13 note with live group list; exit-code table = ours (audited 2026-12-14, superset) with
  namespace fixed to kimun.face.cli.errors; stores: robocop "vigentes 2026-12-14" + our "vivo 2026-12-13 ingest";
  declare rows: robocop read/anchors (newer: lib.languages + code anchors), add merged (--by/--entry) + our remove;
  mcp: robocop module paths (face.mcp/face.cli.main) + our schema-types sentence; tool table = our superset + robocop
  code_eval note; serve routes = robocop table 2026-12-14 + our 2026-12-13 curl-verified listing; "no contesta" =
  ours (python/kimun exists since 2026-12-13) + robocop capa G / Node host bullets.
- docs/v2/17-estandares.md — single tree-sitter row merged: both dated notes (YAML 2026-12-04, injections;
  code symbol anchors as Web Annotation 2026-12-14 + test name).
- src/kimun/face/cli/main.cljc (3 hunks) — help text union: robocop's richer pkg flags line + our pkg init/doctor;
  robocop's sparql line; our declare add/remove/anchor/terms/about (superset); mcp line union
  (declare, stores, code, eval, plugins, types, models, graph, sexpr) + our resident lines.
- test/kimun/lib/rdf/turtle_test.cljc — union: our recursive-anchor test + robocop's code-anchor Web Annotation tests (with-pod).
- desk/inbox/20261116-...-closeout-the-tests-gate....md — robocop's newer at/acknowledged_at (2026-12-14) + ack_reason kept.

modify/delete (8, desk/drawer/tasks): accepted robocop deletions; our side had them done/superseded and the
code is present in merged tree (scripts/deskops_compare.py, lib/declare/{generate,authoring,propagate}.cljc,
apply-writeback!/apply-structural-edit!/amend).
Deleted: task-compare-declare-about-with-the-sldb-edge-index-on-the-desk, task-declared-debt-of-the-new-path,
task-deskops-views-as-declare-generate-recipes, task-documentos-reversibles-generados-desde-el-grafo,
task-editar-diagramas-con-notacion-y-que-vuelva-al-grafo, task-editor-estructural-mas-alla-de-bloques,
task-fichas-and-graph-queries-over-propositions, task-propagar-ediciones-de-markdown-y-codigo-con-nodos-de-correccion.

## tests (worktree, KIMUN_POD = main checkout pod, flock + memcap 3, RAM available >= 4.5Gi)

bb lint: rings and docstrings ok: 166 files, 27 packages; versions ok: every manifest matches versions.edn
bb test kimun.face.cli.graph-test kimun.face.cli.main-test kimun.lib.pkg.resolver-test:
  {:test 34, :pass 531, :fail 0, :error 0, :namespaces 3}
bb test kimun.lib.rdf.turtle-test (extra, merged test file):
  {:test 13, :pass 125, :fail 0, :error 0, :namespaces 1}
include check (pre-commit hook): ok: true

NO push. Main checkout untouched.

## tester — full suite on merged tree 84871b76 (worktree /tmp/kimun-merge)

env: KIMUN_POD=/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter; flock /tmp/kimun-bb.lock + memcap 3;
RAM available 5.0Gi before, >=4.5Gi during (abort threshold 3GiB not hit).
worktree has no pod build and no adapters venv: symlinked read-only
adapters/semantic/.venv -> main repo .venv and pods/treesitter/target/release -> main repo release; both removed after (tree clean).

- bb lint: rings and docstrings ok: 166 files, 27 packages; versions ok: every manifest matches versions.edn
- bb test (full): 140 namespaces, 850 tests, 8238 assertions, 581 s
  {:test 850, :pass 8233, :fail 3, :error 1, :namespaces 140}
- bb oracle: 14 rows, 0 mismatches

failures (all environment, worktree without pod at pods/treesitter/target/release):
- FAIL kimun.face.cli.bundle-repl-test / compiled-babashka-bundle-runs-repl-plugins-typing-and-datalevin
  "release: no tree-sitter pod compiled for linux-amd64: expected target/pods/linux-amd64/pod-kimun-treesitter (CI staging)
   or pods/treesitter/target/release/pod-kimun-treesitter (run `bb pod`). Pass --without-pod to build a bundle with no pod on purpose."
  expected: (zero? (:exit rel-res)) actual: (not (zero? 2)); plus consequential ERROR NullPointerException at babashka.fs$file_name
  after the failed build (subsequent assertions in the same test).
- FAIL kimun.face.cli.release-test / local-bb-release-bundle-runs-without-bb-on-path (2 assertions, same test)
  "the extracted tarball runs with PATH=/usr/bin:/bin stores health / declare read from the bundle"
  expected: (zero? (:exit hl)) actual: (not (zero? 3)); expected: (= "ok" (get-in ... [:data :verdict])) actual: (not (= "ok" nil))
  (bundle built without pod → release_test: SKIPPED pod smoke)
- re-run with the worktree pod staged (read-only symlink): bb test kimun.face.cli.bundle-repl-test kimun.face.cli.release-test
  {:test 6, :pass 95, :fail 0, :error 0, :namespaces 2} → both green, no merge regression.

No commits, no pushes. Tree clean after cleanup.
