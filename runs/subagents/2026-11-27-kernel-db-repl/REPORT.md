# REPORT — T2: Kernel Typed DB, Pure S-expression REPL, Live `sci` Session, & Shared Declaration Helpers (2026-11-27)

Worktree: `/tmp/kimun-t2-kernel-wt` (detached HEAD off `main` `e02e56e2`).

## Files Created / Modified

- `src/kimun/kernel/types.cljc` (Ring 0 pure, no `#?`, no global mutable defs):
  - `node-kinds`, `node-kind`, `ancestors-of`, `matches-term?`, `valid-type-def?`, `valid-plugin-def?`, `valid-command-def?`.
- `src/kimun/kernel/db.cljc` (Ring 0 pure immutable DB, no `#?`, no global mutable defs):
  - `empty-db`, `transact` (`:def-relation`, `:assert` with canonical `:id` via `canon/digest` and `:also-at` deduplication, `:def-type`, `:bind-type` registering `:type-bindings` and asserting `"isa"` proposition, `:def-plugin`, `:def-command` stripping `:handler` from DB EDN).
  - Queries: `relations`, `types`, `plugins`, `commands`, `summary`, `terms`, `about` (both term queries with dotted hierarchy / 1-level proposition references AND proposition ID queries via `{:proposition id}` map, `{:proposition id}` / `{:proposition true}` option, or `{:kind :proposition}`), `about-path` (via injected `match-glob-fn`), `typed-nodes` (filtered by dotted `:type` / `:kind`), `q` (with `nil` / `:_` / `'_` wildcards and dotted term matching unless `:exact true`).
- `src/kimun/kernel/repl.cljc` (Ring 0 pure S-expression interpreter over `db`, no `#?`, no global mutable defs):
  - `eval-form` & `eval-forms` supporting `def-relation`/`relation`, `assert-prop` (including nested `assert-prop`, `at`, `files`, `generated`, `quote`), `def-type`, `type-of`, `def-plugin`, `def-command`, `q`, `about`, `about-path`, `terms`, `typed`, `types`, `plugins`, `commands`, `relations`, `summary`, `help`, and `do`.
- `src/kimun/engine/session.cljc` (Ring 2; requires only `babashka.fs`, `clojure.string`, `kimun.host.default`, `kimun.kernel.{db,err,repl,types}`, `sci.core`):
  - `open`, `snapshot`, `eval!`, `load-sources!`, `dispatch!`.
  - Pinned `sci` context (`sci/create-ns 'kimun.session nil`), sandboxed (`:classes {:allow []}`, `:deny '[slurp spit load-file load-string require use import]`), exposing full `clojure.core` + live DB/REPL macros and query functions, dynamic command handler storage (`:handlers`), atomic `load-sources!`, and 1-arg `(fn [ctx])` / 3-arg `(fn [args opts ctx])` `dispatch!`.
- `src/kimun/surface/declare.cljc` (extended):
  - **Shared `fn?` helpers (Option 3):** Preserves `evaluate-file`'s 6-arg signature `[host text file info imports timeout-ms]`; captures non-vocabulary, non-macro `fn?` public vars via `(ns-publics context)` in `::helpers` metadata on file results and passes them via `::helpers` metadata on `imports` into downstream `make-ctx` `:namespaces`, enabling both `:refer` and `:as` sharing of `defn` / `(def f (fn ...))` helpers (including helper-only contexts with 0 relations) while keeping scalar `def`s (e.g. `def z 5`) unshared so `test/kimun/surface/declare_project_test.cljc` stays green untouched.
  - **Governed vocabulary forms:** `def-type`, `type-of` (records `:type-bindings` and emits `"isa"` proposition via `emit-nodes!`), `def-plugin`, and `def-command` (2/3/4 arities, stripping `:handler` into metadata `:command-handlers` / `::command-handlers` and `command-handlers` accessor), omitting empty extension keys when unused.
- `src/kimun/kernel/datalog.cljc` (Ring 0 pure, no `#?`, no global mutable defs):
  - Canonical Datomic/Datalevin schema (`kimun-schema`), deterministic `node-entity-id`, `db->tx-data` (omitting nil values, emitting node entities before propositions), `db->datoms`, and pure Ring 0 Datalog `q` (relation/coll/tuple/scalar `:find`, `:in` with `%` rules, joins, predicates, `(not ...)`, fixpoint recursion) + `pull`.
- `src/kimun/host/datalevin.cljc` (Ring 1 adapter):
  - Lazy, offline-first Babashka pod adapter for `huahaiy/datalevin` `1.2.10` (`dtlv` discovery via `$KIMUN_DATALEVIN_POD`, `<bb>/../lib/dtlv`, `~/.babashka/pods/repository/...`, plus `ns-publics` caching so pod calls succeed inside nested `sci` sandboxes, `open-conn` supporting both durable LMDB dir and ephemeral `nil`, `db-of` connection unwrapping, `sync-kernel-db!`, `q`, `pull`, `schema`).
- `src/kimun/host/treesitter.cljc` (hardened `@pod` var caching): caches `ns-publics` alongside `:ns` so pod calls work safely inside nested SCI plugin closures.
- Tests:
  - `test/kimun/kernel/datalog_test.cljc`
  - `test/kimun/host/datalevin_test.cljc`
  - `test/kimun/kernel/db_test.cljc`
  - `test/kimun/kernel/repl_test.cljc`
  - `test/kimun/engine/session_test.cljc`
  - `test/kimun/surface/declare_helpers_test.cljc`

## Design Edge Cases Found & Handled

1. **Nested SCI `find-ns` shadowing with pods:** Calling `find-ns` while `sci/eval-string+` evaluates user expressions resolves against the sandboxed inner SCI context. Caching `(ns-publics ...)` in the host adapter (`host.datalevin/loaded-vars` and `host.treesitter/pod`) makes pod invocations completely immune to caller SCI context.
2. **Datalevin pod `conn` vs `(d/db conn)`:** `pod.huahaiy.datalevin/q` silently returns `#{}` when given a connection directly instead of `(d/db conn)`; `host.datalevin/db-of` checks `conn?` and unwraps automatically.
3. **`fn?`-only helper sharing vs `declare_project_test/only-relations-are-shared`:** Per caller guidance (Option 3), sharing public `fn?` helpers (`defn` / `(def f (fn ...))`) preserves `declare_project_test` untouched (`def z 5` stays unexported) while resolving cross-file helper sharing for governed declarations, readers, and recipes.
4. **`evaluate-file` 6-arg signature compatibility:** `declare_project_test` wraps `declare/evaluate-file` via `with-redefs` with 6 exact args `[host text file info imports timeout-ms]`. Passing `::helpers` on `imports` metadata and result metadata preserves 100% compatibility.
5. **Vocabulary symbol exclusion & `name-arg-form`:** `sci`'s `(ns-publics context)` includes injected vocabulary functions (`at`, `files`, etc.), so `vocabulary-symbols` explicitly filters them out of exported helpers. Additionally, `name-arg-form` ensures a `defn` sharing a name with a command/plugin/type (e.g. `(defn status ...)` + `(def-command my-plugin status {...} status)`) keeps the symbol name `'status` instead of evaluating the name slot to a `fn` object.
6. **`type-of!` proposition emission in `declare.cljc`:** `type-of!` converts its target once via `node-of` and calls `emit-nodes!` directly (avoiding double `node-of` validation that would reject raw `{:files ...}` / `{:term ...}` maps lacking `::node` metadata).
7. **Canonical ID consistency:** `kernel.db` hashes `{:r r :a a :b b :context ctx}` via `canon/digest`, producing identical IDs to `surface.declare` (verified against `declare_test`'s frozen SHA-256 `44d0eb63...`).

## Validation Evidence (`runs/subagents/2026-11-27-kernel-db-repl/`)

- `lint.txt` (`bb lint`): `rings and docstrings ok: 124 files` (exit 0)
- `oracle.txt` (`bb oracle`): `9 rows, 0 mismatches` (exit 0)
- `include-check.txt` (`./bin/kimun include check --format text`): `ok: true`, all findings `0` (exit 0)
- `directed.txt` (26 namespaces including `datalog_test` and `datalevin_test` with real Datalevin `1.2.10` pod + `KIMUN_POD` + `flock`):
  `SUMMARY: {:test 187, :pass 1791, :fail 0, :error 0, :namespaces 26}` (exit 0)
