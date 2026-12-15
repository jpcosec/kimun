# K3 — `edit-file!` in the SDK

Branch `k3-edit` from `origin/main` (4f76fb97), worktree `/home/jp/proyectos/kimun-wt-k3`.
RAM protocol followed throughout: every `bb`/`bin/kimun` call under
`flock /tmp/kimun-bb.lock env KIMUN_POD=… ~/bin/memcap 3 …`, `free -h` checked
first (MemAvailable ≥ 5 GiB at every run), targeted namespaces only.

## What was built

- **Engine** (`components/ops/src/kimun/ops/edit.cljc`, new): pure port of the
  legos `fs-edit` matcher/`apply-edits`, adapted to the SDK contract —
  per-edit `:replace-all?` (not one global flag), string or keyword keys,
  typed errors via `kimun.base.interface.err/raise`: `:edit/missing`,
  `:edit/ambiguous` (`:occurrences`), `:edit/overlap`, `:edit/span-too-large`,
  `:edit/invalid`, always with `:edit <index>` in ex-data. Matchers in order:
  `:exact`, `:line-trimmed`, `:whitespace-normalized`, `:indentation-flexible`,
  `:typographic`; the answer carries `:matchers` per edit, `:replacements`,
  `:diff`; CRLF preserved.
  - Span guard = the legos rule, named in the docstring: a fallback span with
    **more than twice the lines of `old`** (`> (line-count span) (* 2 (max 1
    (line-count old)))`) is refused. In legos the block matchers can only
    span exactly `old`'s line count, which makes the guard unreachable; here
    the whitespace matcher is a squashed-whitespace search (every whitespace
    run → one space, newlines included, mapped back to original offsets), so
    a one-line `old` can match a many-line span and the guard real­ly fires
    (tested). Intra-line whitespace cases behave as legos.
  - `:indentation-flexible` is kept for parity but is shadowed by
    `:line-trimmed` (dedent-equal lines are trim-equal), exactly as in legos;
    the test accepts either matcher for the indentation case and asserts the
    resulting text.
- **SDK** (`kimun.ops.sdk`): `edit-file!` next to `write-file!`, catalog entry
  (`:read-only false`, write side; read-only Code Mode untouched).
  `:expected-hash` is required (`:edit/expected-hash-required`); it is checked
  against the snapshot read through `activity/resolve-entry` (mismatch →
  `:authoring/conflict`, same data shape as the funnel, nothing written), all
  edits are matched against that one snapshot (any typed failure → nothing
  written), and the result goes through the existing `save!`/`guarded-save!`
  path — i.e. K1's funnel `record-write!` with declaration checks and
  before-write hooks: the answer carries `:activity`, `:actor/:reason/:group`
  pass through, `revert!` restores. The hash is re-checked by
  `save-document!`/the funnel at write time.
- **Error plumbing**: `"edit"` added to the exit-by-namespace table (3 =
  rejected input; `missing`/`ambiguous`/`conflict` still win by name → 1/2/4)
  and to `kimun.session.session/unwrap-error`'s domain set, without which
  `:edit/*` errors surfaced as `session/eval`.
- **Surfaces**:
  - CLI `kimun edit FILE --edits EDN|-f FILE --expected-hash H [--actor|--reason|--group]`
    (new group `edit` in main + specs + usage; one `(edit-file! …)` eval, so
    hooks/funnel apply). Missing hash or bad EDN ⇒ `cli/usage` (6).
  - MCP `kimun_edit_file` (write; `edits` as an EDN string since the schema
    validator only supports scalar/array-of-scalar types). Tool count 44 → 45;
    docs 06 table/count and the both-ways doc tests updated.
  - HTTP `POST /api/author/edit` `{path, edits, expected_hash|expected-hash, actor?, reason?, group?}`
    (`:paths [:path]` guard), docs 06 §4 updated (route↔doc test).
  - Python `kimun.edit.edit_file` (+ `serve` client `author_edit`), docs 18 §6.
  - docs/v2/06 §3 `edit` row, §mcp row + count, §4 route row; docs/v2/18 §6 rows.

## Evidence (targeted runs only)

- `bb test kimun.ops.edit-test` — 7 tests, 53 assertions, 0 failures
  (exact, ambiguous, missing naming index 1, overlap, per-edit replace-all,
  each fallback matcher, span guard trigger + predicate, invalid edits,
  CRLF; SDK: missing/stale hash, atomicity of a failing later edit,
  `:matchers`/`:activity` with actor/reason/group, `revert!` restores).
- `bb test kimun.cli.commands.edit-test kimun.cli.main-test` — 17 tests,
  395 assertions, 0 failures (inline + `-f`, exit 6/4/1 mapping).
- `bb test kimun.mcp.mcp-test kimun.http.core-test kimun.http.models-fields-test`
  — 33 tests, 682 assertions, 0 failures (tool table 45 both-ways vs docs,
  argv of `kimun_edit_file`, `POST /api/author/edit` is one SDK call).
- `bb test kimun.ops.activity-test kimun.ops.sdk-test` — 22 tests, 240
  assertions, 0 failures; `kimun.errors.errors-exit-test` — 60 assertions, 0.
- `bb lint` — rings and docstrings ok (288 files), versions ok.
- `bb oracle` — 14 rows, 0 mismatches.
- `bin/kimun include check` — ok, all findings 0.
- `python3 -m pytest tests/test_edit.py tests/test_serve.py tests/test_history.py`
  (in `python/`) — 23 passed.

No poly/JVM check (no JVM on this machine); the Polylith rule was respected
by hand: the engine lives inside the `ops` component, bases only call the SDK
through `eval`/`kimun.ops.interface.*`.
