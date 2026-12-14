# Exit-code audit — task-auditoria-de-codigos-de-salida-claves-muertas-y-errores-que-caen-a-70

Tree: working tree as found (JP WIP), no checkout/reset/stash. No commit.

## 1. Audit

`runs/subagents/2026-12-14-exit-audit/audit.clj` walks every `.clj[cs]?` under `src/`, matches
`fail|raise|failure|err/raise|err/fail|out/failure` + a namespaced keyword, and evaluates
`kimun.face.errors/exit-for` for each type. Output: `audit-output.txt`.

| | before | after |
|---|---|---|
| raised types | 211 | 211 |
| exit 3 | 93 | 156 |
| exit 4 | 4 | 8 |
| exit 5 | 15 | 16 |
| exit 7 | 2 | 8 |
| exit 70 | **79** | **4** |

The four left at 70 are deliberate internal ones: `action/failed`, `cli/unexpected`,
`datalevin/missing-fn`, `detector/closed` (explicit entries in `exit-by-type`).

## 2. Families mapped (errors.cljc)

- 3 (input rejection): `action` `amend` `canon` `datalog` `db` `pkg` `propagate` `reason` `repl`
  `sparql` `support` `trees` `vocab`.
- 7 (capability / missing dependency): `rdf`; explicit `authoring/locked-sources-required`,
  `datalevin/unavailable`, `engine/unsupported`, `pkg/engine-not-synced`, `sparql/read-only`.
- 4 (conflict): `write`; explicit `pkg/exists`, `resident/already-running`.
- 5: explicit `store/corrupt`, `mcp/no-runner`. 1: `scxml/unknown-machine`. 3 explicit:
  `doctor/failed` (the command already passed 3). 70 explicit: the four above.

## 3. Dead namespace keys removed (zero raised types in `src/`)

`edges find index links query route sections store` — audit prints
`raised types in the retired namespaces == none`. `:store/corrupt 5` was added explicitly so the
store contract keeps its code. `semantic` is NOT removed: `:semantic/*` is raised in
`src/kimun/lib/rdf/process.cljc` (a variable-held type the regex does not see).

## 4. Tests and doc

- `test/kimun/face/errors_exit_test.cljc`: new `the-families-a-users-input-breaks-are-rejections`
  (families, explicit overrides, retired keys).
- `docs/v2/06-superficies-y-cli.md` §1: intro of exit codes + the whole table rows 1..70 rewritten
  to match `errors.cljc`.

## 5. Validation

| check | result |
|---|---|
| `bb test errors-exit face.cli.main` | 3 tests + 17 tests, 307 asserts, 0 fail |
| `bb lint` | rings and docstrings ok (166 files, 27 packages), versions ok |
| `bb test` (full, MemAvailable 5.2 GiB) | 141 namespaces, 853 tests, 8229 asserts, 0 fail, 0 errors |
| `bin/kimun include check` | `ok: true`, six counters 0, `staged?: false` |
| `deskops graph missing --root .` | `No missing graph references found.` |

## 6. Gate

`test/kimun/face/errors_exit_test.cljc` now carries the gate too:
`no-raised-error-type-falls-into-unexpected` re-scans `src/` with the same pattern and fails when
any raised type reaches 70 outside `#{:action/failed :cli/unexpected :datalevin/missing-fn
:detector/closed}`. `bb test errors-exit` → 4 tests, 60 assertions, 0 fail (~0.4 s).
