# K2 — content search in the SDK (`grep`)

Branch `k2-grep` from `origin/main` (12a881c5), worktree `/mnt/ssd/wt/kimun-k2`.
`origin/main` had not moved at commit time (no merge needed).

## What was built

One operation, four surfaces, all over `kimun.ops.sdk.grep/grep-project`
(pure Clojure, no `rg`/`grep` subprocess, read-only, writes nothing):

- **Core** (`components/ops/src/kimun/ops/sdk/grep.cljc`, exposed as
  `kimun.ops.interface.sdk.grep`): pattern is a regex unless `:literal true`;
  `:ignore-case`; `:glob` one or more include globs in kimun's syntax
  (`kimun.declare.include/compile-glob`); `:context N` lines before/after
  (clipped at file edges); `:limit N` with `:truncated true` when a match
  beyond the limit exists. File list is `sdk-files/repo-file-list` — git
  `ls-files --cached --others --exclude-standard` (tracked + untracked
  non-ignored), walk fallback outside a repo, `.git`/`.kimun` excluded.
  Binary files (NUL byte) are skipped and do not count in `:files-searched`
  (files examined = after glob filter, before stopping at the limit witness).
  Answer `{:matches [{:path :line :column :text :before [..] :after [..]}]
  :files-searched n :truncated bool}`, deterministic (path, line; column is
  the 1-based first match of the line). Bad regex / blank pattern / bad
  option values raise `:cli/usage` (exit 6).
- **SDK**: `(grep pattern)`, `(grep pattern opts)` in `make-sdk-fns`, catalog
  entry in `sdk.catalog` (read-only).
- **CLI**: `kimun grep PATTERN [--glob G]... [--literal] [--ignore-case]
  [--context N] [--limit N]` (`bases/cli/.../commands/grep.cljc`, specs in
  `kimun.cli.specs`, group + usage line in `kimun.cli.main`). Root = nearest
  `kimun/` ancestor, else git top, else cwd. Opens no session.
- **MCP**: `kimun_grep` (read-only, `:raw` so a pattern may start with `-`;
  argv always puts `--` before the pattern).
- **HTTP**: `GET /api/grep?pattern=...&glob=...` (`glob` repeats — read from
  the raw query string since the core parser keeps the last value),
  `literal=1`, `ignore-case=1`, `context=`, `limit=`.
- **Code Mode**: `sdk/grep` is the 11th read-only `sdk/*` function
  (catalog in `kimun.code-mode.code-mode`, adapter in
  `kimun.cli.code-mode-worker` over the CLI argv).
- **Docs**: `docs/v2/06` (group bullet, `### grep` section, MCP table row +
  count 40→41, `§4` route row) and `docs/v2/18 §6` (module list + `kimun.grep`
  row). Both doc-comparison tests (MCP table both ways + stated count; every
  route named) pass.
- **Python**: `python/kimun/grep.py` — `grep(pattern, project=None, *,
  glob=..., literal=False, ignore_case=False, context=None, limit=None)`,
  exported in `kimun/__init__.py`; `python/tests/test_grep.py` (argv shape,
  literal+single glob, bad-regex `KimunError` exit 6).

## Tests

- `components/ops/test/kimun/ops/sdk_grep_test.cljc` (11 tests, 57 assertions):
  regex vs literal, ignore-case, context at file start/end, glob filtering
  (incl. `*` staying in-segment, union of globs), gitignored + binary files
  skipped over a real temp git project, limit/truncated (and not truncated
  when all fit), empty result, bad regex and other bad inputs as
  `:cli/usage`, catalog presence.
- `bases/cli/test/kimun/cli/commands/grep_test.cljc` (4 tests): CLI, SDK eval,
  HTTP route (repeated `glob`), MCP tool and Code Mode `sdk/grep` over one
  temp git project; usage errors exit 6.
- Updated for the wider tables: `kimun.mcp.mcp-test` (tool list, grep argv
  cases, count 40→41), `kimun.code-mode.code-mode-test` (catalog 10→11, grep
  forwarding), `kimun.cli.code-mode-mcp-test` (counts 10→11).

## Gate evidence (all under `flock /tmp/kimun-bb.lock … memcap 3`, `KIMUN_POD` set)

```
$ bb test grep
rings and docstrings ok: 280 files, 27 packages
versions ok: every manifest matches versions.edn
{:test 15, :pass 83, :fail 0, :error 0, :namespaces 2}

$ bb test mcp code-mode models-fields   (after the 40→41 fix, mcp-test rerun green)
{:test 11, :pass 579, :fail 0, :error 0, :namespaces 2}   ; cli.code-mode-mcp-test + mcp-test

$ bb test sdk-test repl-plugins commands.code graph-ops
{:test 34, :pass 321, :fail 0, :error 0, :namespaces 6}

$ ~/jdk/bin/java -jar ~/poly/poly.jar check
OK

$ bb oracle
14 rows, 0 mismatches

$ ./bin/kimun include check
{"ok": true, ... "findings": all 0}

$ PYTHONPATH=python adapters/semantic/.venv/bin/python -m pytest python/tests/test_grep.py -q
3 passed
```

Manual smoke (worktree root): `bb cli grep grep-project --glob components/ops/** --limit 2
--context 1` answered 2 matches with `:truncated true`; `bb cli grep (` answered
`:cli/usage` exit 6 naming the pattern.

## Merge notes for the coordinator

K1/K4 were expected to touch the same registration points; conflicts to
expect and resolve additively: `docs/v2/06` (MCP count line, new rows in §3/§4),
`docs/v2/18 §6` table, `kimun.ops.sdk` `make-sdk-fns` + `sdk.catalog` entries,
and the Code Mode "11 read-only functions" counts if another branch also adds
an `sdk/*` function.
