# Tester validation — plugin mount by relative lock path (2026-12-12)

Task: `desk/tasks/task-montar-plugins-externos-en-kimun-por-kimun-lock-edn-con-rutas-relativas-onto-ring1-readers-ring3.md`
Independent, no edits. HEAD `01a7d6a8`, no commit by executor (working tree dirty: docs §3.3,
`resolver_test.cljc` modified; `locked_plugins_test.cljc`, `test/fixtures/plugins/` untracked).
MemAvailable 3.6–4.0 GiB; bb serialized under `flock /tmp/kimun-bb.lock`. Log: `tester-validation.log`.

## Verdict: PASS (4/4)

| # | check | result |
|---|---|---|
| 1 | `bb lint` | PASS — 164 files, 27 packages; versions ok |
| 2 | `bb test resolver-test locked-plugins-test` | PASS — 12 tests, 70 assertions, 0 fail, 0 error (resolver 9/53, locked-plugins 3/17) |
| 3 | `bb oracle` / `include check` | PASS — 14 rows, 0 mismatches; `ok: true`, findings 0, `warnings: []` |
| 4 | independent temp host | PASS — `ok true`, `by-origin {bundled 21, project 0, locked 2}`, findings `[]` |

### 4. Independent probe (built by tester, not the tests' helper)

`/tmp/kimun-tester-host` with `kimun.lock.edn`:
`[{:id fake/onto :path "../../home/jp/proyectos/kimun/test/fixtures/plugins/fakeonto"}
  {:id fake/readers :path "../../home/jp/proyectos/kimun/test/fixtures/plugins/fakereaders"}]`

- `bin/kimun pkg check` from that cwd → `ok: true`, `warnings: []`, 23 packages,
  `by-origin {bundled 21, project 0, locked 2}`, `findings: []`.
- Locked manifests resolved **absolute, outside the root**:
  `/home/jp/proyectos/kimun/test/fixtures/plugins/{fakeonto,fakereaders}/pkg.edn`; ids
  `fake/onto`, `fake/readers`; ring order places `fake/onto` at 8 and `fake/readers` last.
- Ring 3 in session: `kimun declare read` → 1 reading,
  `{"pattern" "notes/**/*.md", "at" {"file" "locked:fake/readers/src/fake/readers.clj", "line" 30},
  "matched" 1, "propositions" 2, "errors" 0}` — the external locked package loaded in-session.

### Corroboration of "zero source changes"

- `src/kimun/lib/pkg/resolver.cljc` not modified (`git status` clean for it; last commit
  `e9a73e9d`).
- Fixtures are the claimed 4 files (`fakeonto/pkg.edn`, `fakeonto/src/fake/onto.clj`,
  `fakereaders/pkg.edn`, `fakereaders/src/fake/readers.clj`).
- Doc sentence present at `diseno-anillos-templates-y-paquetes.md:116` (path resolves against
  project root, may escape with `../`, Ring 1/3 load like project packages).

## Notes

- Failure modes (`:pkg/lock-id-mismatch`, `:pkg/lock-missing`) are covered by the test file only;
  not re-probed manually.
- Temp host left in place at `/tmp/kimun-tester-host` (harmless, outside the repo).
