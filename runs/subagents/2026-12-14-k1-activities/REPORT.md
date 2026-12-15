# K1 — provenance and revert for every write

Branch `k1-activities` from `origin/main` (12a881c5), worktree `/mnt/ssd/wt/kimun-k1`.
Parallel K4 (`k4-pod`) untouched; both touch docs 06/18 — merge expected at integration.

## What was built

- **Funnel**: new ops component namespace `kimun.ops.activity` (+ interface
  `kimun.ops.interface.activity`) with `record-write!` as the single write path:
  resolves paths (project or declared external root), snapshots before/after,
  writes (default atomic write, or a caller `:write-fn`), optional
  `:validate` (on failure: restore before-state + remove created dirs, record
  nothing), stores both versions as git blobs, commits one activity, fires
  `:after-activity`, mirrors as prov, answers `:activity`.
  All SDK writers route through it via `guarded-save!`/`guarded-save-many!`
  in `ops/sdk.cljc` (which wrap the authoring `save-document!` /
  `save-documents!` calls — with their declaration checks, before-write hooks
  and expected-hash merge — as the funnel's `:write-fn`):
  `write-file!`, `save-blocks!`, `save-many!`, `declare-add!` (both branches),
  `generate!`, `write-projection!`/`fields-remove!` (hence CLI `fields set`),
  `author-structural-edit!`, the contributions log, and the new `delete-file!`.
  `ops/declare` `add-form!`/`remove-form!`/`generate!` (incl. the generated
  manifest) and CLI `models add-field`/`remove-field` (validate-after-write
  replaces spit+rollback-spit) also go through `record-write!`.
  Remaining direct disk writes in those files: one temp-file `spit` used to
  evaluate a single declaration file (scratch, not a project write).
- **Log**: git ref `refs/kimun/activities`, one chained commit per activity
  (temp index → tree with `activity.edn` + `entries/<i>/{before,after}` blobs;
  `git hash-object -w` for content; lock in the git dir). No working-tree or
  index touched. Without git: `.kimun/activities/<id>/` + `index.edn`.
  No `kimun/activities.edn`. Test invariant: `git status --porcelain`
  byte-identical before the writes and after reverting them.
- **Record**: `:id :actor :op :at :reason? :group? :reverts?
  :entries [{:path :before :after :created-dirs}]`,
  before/after `{:sha256 :git-blob}` or `:absent`.
- **revert!**: id | [ids] | `{:group g}`, LIFO; validates all (simulation per
  path through LIFO order) before writing — mismatch (incl. `:after :absent`
  now existing) raises `:write/conflict` with one unified diff per file and
  writes nothing; applies under the `save-documents!` lock
  (`.kimun/write.lock`), deletes when `:before :absent`, removes emptied
  `:created-dirs` deepest-first; the revert is an activity with `:reverts`;
  already-reverted answers `{:status :already-reverted :already-reverted [ids]}`
  (computed chronologically; reverting a revert un-reverts its targets).
- **External roots**: `:include/external-roots` in `kimun.include.edn`
  (new allowed key in `declare.include/parse`) or opts/session
  (`make-sdk-fns :external-roots`, per-call opts); blobs in the project repo;
  anything else `:write/outside-roots`, nothing written.
- **Hook + mirror**: `:after-activity` added to `graph.db/hook-triggers`
  (the def-hook machinery's allowed `:on` set); the SDK fires it after commit
  (subject = activity id, hook session ops transacted). Mirror:
  `engine/prov-activity` record + `:activity-id/:op/:group?/:reverts?` via
  `apply-delta!`; `rebuild-mirror!` (dedupe by `:activity-id`) runs on every
  SDK reload (wrapped `reload-fn` + `reload!`).
- **Surfaces**: SDK `activities` (filters `:group :actor :path :since`),
  `activity`, `revert!`, `delete-file!` (+ catalog entries); CLI group
  `history list|show|revert` (+ main group/usage, specs `:group/:actor/:reason`);
  MCP `kimun_history_list|show|revert` (40 → 43 tools, doc + tests updated);
  HTTP `GET /api/history`, `GET /api/history/show`, `POST /api/history/revert`;
  docs 06 (CLI/MCP/HTTP tables + counts) and 18 §6; Python `kimun.history`
  module + tests. Support: `projection.interface.write/with-write-lock!` and
  `declare.interface.authoring/classify-kind` exported through their interfaces.

## Gates (all under `flock /tmp/kimun-bb.lock`, memcap 3, KIMUN_POD set)

- `poly check` → OK
- `bb lint` → rings/docstrings/versions ok
- `bb oracle` → 14 rows, 0 mismatches
- `bin/kimun include check` → clean (0 findings)
- `bb test kimun.ops.activity-test` → 8 tests, 66 assertions, 0 fail
  (funnel coverage per writer, recoverable blobs, LIFO group revert,
  conflict+diff writes nothing, already-reverted, created-dirs cleanup,
  external roots accept/reject, git-status invariant, non-git fallback,
  hook fired, mirror rebuilt on reload)
- targeted suites green: `kimun.projection.write-tx-test`,
  `kimun.ops.declare-test`, `kimun.ops.sdk-test`, `kimun.cli.models-test`,
  `kimun.cli.commands.*` (fields/models), `kimun.mcp.mcp-test` (incl. doc-table
  comparison both ways), `kimun.http.core-test`, `kimun.http.models-fields-test`
  (routes-in-docs), `kimun.graph.*`, `kimun.action.hooks-test`,
  `kimun.session.engine-test`
- Python: `pytest python/tests` → 81 passed, 3 skipped (incl. new
  `test_history.py`, 4 tests)

Not run: full `bb test` (coordinator's gate per AGENTS.md).

## Notes / decisions

- `record-write!` lives in the ops component (above `declare`/`projection`),
  so authoring cannot call it directly without breaking the rings; instead
  the ops SDK wrappers funnel every authoring call, and `ops/declare` + CLI
  models call it directly. K3's `edit-file!` and K5 should call the same funnel.
- Unchanged entries are excluded from an activity; a no-op write records
  nothing (`:activity nil`).
- Revert writes directly under the save-documents lock (not through
  `save-documents!`): restoring a previously-valid state needs no declaration
  re-check, and one lock keeps it atomic.
- History CLI/ops paths have no live session, so no prov mirror/hook there;
  the SDK path (eval/MCP-write/HTTP author routes) has both.

Merged origin/main (039efc4e, docs namespace paths) after the first push; activity + MCP tests re-run green on the merge. Final tip is the merge commit on top of the K1 commit.
