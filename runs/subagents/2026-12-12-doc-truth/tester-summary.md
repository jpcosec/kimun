# Tester validation — doc truth pass (2026-12-12)

Task: `desk/tasks/task-doc-truth-pass-decisiones-pendientes-12-y-05-estado-vs-codigo-actual.md`
Independent run, no code edits, no `bb`. MemAvailable 8.4–8.6 GiB. HEAD dirty: 3 docs +
task file modified (no commit), as claimed.

## Verdict: PASS (2 minor citation imprecisions, non-blocking)

### 1. Citations (all exist and support the claim)

| citation | verdict |
|---|---|
| `ops/sdk.cljc:58-60` | PASS — `contributions-file` = `"kimun/contributions.edn"`, docstring "proposals and every decision about them, in order" |
| `ops/sdk.cljc:890-892` | PASS — comment + `log-rel contributions-file` wiring (actual write at `:893-895`) |
| `kernel/trees/language.cljc:97-108` | PASS — `check-all` rejects >1 `:reads-unaccepted`; `unaccepted-reader` "`check-all` allows at most one" |
| `lib/languages.cljc:7-8` | PASS — ":reads-unaccepted true, and the order of the registry does not change any answer" |
| `lib/languages.cljc:21` | MINOR — `:21` is the docstring line; `(def default` is `:20` |
| `lib/declare/generate.cljc` + callers | PASS — file exists (23 KB); `run` @264, `preview` @313, `select-recipes` @278, `writeback-plan` @390; called `sdk.cljc:743` (`generate/run`), `sdk.cljc:1138` (`generate/preview`), `doctor.cljc:297` (`generate/run`), `authoring.cljc:666` (`generate/writeback-plan` doc) |
| `cst_ast.cljc:283-295` | PASS — pod-only `:markdown/parser-unavailable` raise |
| `find src -path '*legacy*'` | PASS — 0 results |
| commits `40331019`, `53a794fb` | PASS — "markdown: blocks pod-only, drop parse-native (decision 11)"; "closeout: task-un-solo-parser…decision-11" |

### 2. Greps on the 3 docs (decisiones-pendientes, 12, 05-estado)

- `solo en la sesión viva` → 0. PASS
- `default sigue siendo native` → 0. PASS
- `parse-native queda como oráculo` → 0. PASS
- `blocks-parity` → 0. PASS
- `primero de la lista` → 1, only `decisiones-pendientes.md:129` (historical report). PASS

Secondary claims spot-checked: decision 11 marked "cumplida el 2026-12-11" with both commits
(`:152-154`); 12 §Deuda "Parser Markdown: sin deuda abierta", pod-only, `grep parse-native src test`
→ 0 confirmed; 05 "Corrección 2026-12-12" note items all hold (`src/kimun/lib/code/` = anchors only;
`db.cljc:108-140` relation registration, `turtle.cljc:25` reification context, `db.cljc:424,559`
`:class` in hook/doc specs); `cst_ast_test.cljc:107 freeform-divergences-golden` exists.

### 3. Tooling

- `bin/kimun include check` → `ok: true`, all six findings 0, `warnings: []`. PASS
- `deskops graph missing --root .` → "No missing graph references found." PASS

## Notes

- Minor: `languages.cljc:21` should be `:20` for `(def default`; `sdk.cljc:890-892` names the log
  wiring, the write itself is `:893-895`.
- `bb lint`/`bb test` not run (out of scope: no bb runs permitted).
