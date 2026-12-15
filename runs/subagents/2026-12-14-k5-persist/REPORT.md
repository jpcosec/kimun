# K5 — what a session asserts survives reload

Branch `k5-persist` from `origin/main` (4f76fb97, which already carries K1),
worktree `/home/jp/proyectos/kimun-wt-k5`. Parallel K3 (`k3-edit`, edit-file!)
untouched; both touch docs 06/18 and SDK registration — merge expected at
integration.

## Decision

Persistence is **explicit, never the default**: a new SDK fn `assert!`
persists; `assert-prop` stays session-only scratch that `reload!` drops
(unchanged semantics, so existing scratch workflows and declaration reading
are untouched).

## What was built

- **`assert!`** (`kimun.ops.sdk`, ring 3): `(assert! {:r r :a a :b b} opts)` or
  `(assert! r a b opts)`. Validated with
  `contributions/check-proposition` (declared relation, tagged nodes; symbols
  are terms), then declared as `(r a b)` through `add-declaration!` — the K1
  funnel `record-write!` — signed `^{:by … :at … :reason …}`. Target file:
  `:to`, else the existing file whose `ns` is `:context` or the relation's
  context, else `kimun/<context path>.clj` created with
  `(ns ctx "Propositions asserted from a session with assert! …")`
  (new `:ns-docstring` opt of `add-declaration!`, creation-only). A relation
  of another context gets `(:require [ctx])` (`:require-context`, as
  `accept-proposal` does). `vocab.*` contexts and relation-without-context
  without `:context`/`:to` fail `persist/no-context` (exit 3).
  `:by`/`:actor` (default resolved author), `:reason` and `:group` pass to
  the activity (`:op :assert!`); the answer is the `declare-add!` answer
  plus `:persisted true`, `:id`, `:proposition`.
- **`retract!`**: `(retract! prop-id [opts])` (id with/without `prop:`).
  Finds the proposition in the live session, takes its declaring file from
  `:at`, removes the matching form via `ops.declare/remove-form!` (now
  honoring `:op`/`:reason`/`:group`/`:actor` opts → `:op :retract!` in the
  funnel), and reloads. A session-only proposition (`assert-prop`,
  `:calculated`) fails `persist/not-persisted` (3), writing nothing.
  Unknown id is `action/unknown-proposal`, like `correct!`.
- **`:reason` survives in the session** (`kimun.session.session`):
  `expand-assert`/`expand-rel` now pass the whole provenance note
  (`form-note`: `:by :reason :replaces :probability`) instead of only
  `:by`, and `assert-fn` transacts `:reason`/`:replaces`/`:probability`
  (the graph `apply-assert` already preserved them). Declared propositions
  read from disk now keep their `:reason` in the live session, as written.
- **Error family `persist`**: registered exit 3
  (`kimun.errors`) and added to `session/unwrap-error`'s allowlist, so
  `persist/*` reaches the envelope unrewritten.
- **Surfaces**: catalog entries `assert!`/`retract!`; no new CLI/MCP/HTTP
  surface — the only existing assert surface was generic `eval`
  (`kimun_eval_write`, `POST /api/eval`), which now reaches both fns; the
  MCP `kimun_eval_write` description names them. Docs 06 (new subsection
  under kernel/eval + exit-3 family list) and 18 §6 (python row). Python:
  `kimun.declare.assert_`/`retract` over `eval` + tests, mirroring
  `serve.eval_`. `reload!` needed no change: persisted forms are ordinary
  declarations.

## Gates (all under `flock /tmp/kimun-bb.lock`, memcap 3, KIMUN_POD set)

- `bb lint` → rings/docstrings/versions ok
- `bb oracle` → 14 rows, 0 mismatches
- `bin/kimun include check` → clean (0 findings)
- `bb test kimun.ops.sdk-test` → 15 tests, 205 assertions, 0 fail (new
  `assert-persists-across-reload-and-retract-removes-it`: signed form +
  activity `:op/:actor/:reason/:group`, survives `reload!` and a fresh
  session, `git status` shows only the declaration file, scratch
  `assert-prop` gone after reload and `persist/not-persisted` on retract,
  `retract!` removes + reload confirms, `revert!` of the `assert!` activity
  removes it, new `:context` creates `kimun/demo/extra.clj` with
  `(ns demo.extra "…")`)
- targeted suites green: `kimun.session.session-test`,
  `kimun.session.repl-test`, `kimun.ops.activity-test`,
  `kimun.ops.declare-test`, `kimun.mcp.mcp-test`
- Python: `pytest python/tests/test_declare.py` → 9 passed (incl. new
  assert/retract argv tests)

Not run: full `bb test` (coordinator's gate per AGENTS.md); no `poly check`
(no JVM on this machine — the Polylith interface rule was respected by
hand: `ops/sdk` calls only interfaces plus its own component's
`kimun.ops.declare`, `session`/`errors` changes stay inside their
components).

## Notes

- `add-declaration!` gained `:group`, `:actor` (alias of `:by`), `:op`
  override and `:ns-docstring` opts; defaults keep `declare-add!`
  byte-identical (its exact-file-text tests still pass).
- Duplicate `assert!` of an already-declared proposition answers
  `:added false` with `:persisted true` and the existing `:proposition`.
- `retract!` reloads the touched file (the wrapped `reload-fn`); with no
  `reload-fn` the session is left as-is, like other declaration writers.

origin/main had not moved at commit time (still 4f76fb97); no merge needed.
K3 touches the same docs/SDK registration — expect a merge at integration.
