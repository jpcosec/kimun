# Report: Read-Only Code Mode over MCP (`task-agregar-code-mode-de-solo-lectura-por-mcp`) — 2026-11-25

## Modules Implemented and Updated

- `src/kimun/surface/code_mode.cljc` (new, pure surface):
  - Defines `max-output-bytes` (`65536`), `default-timeout-ms` (`5000`), and `catalog` describing the read-only `sdk` namespace (`sdk/catalog`, `sdk/read`, `sdk/anchors`, `sdk/terms`, `sdk/about`, `sdk/about-path`, `sdk/members`, `sdk/changed`, `sdk/seen`, `sdk/health`; never `add` or `generate`).
  - Implements `eval-code` using `sci.core/eval-string+` explicitly pinned to `{:ns (sci/create-ns 'kimun.code nil)}`, `:classes {:allow []}`, and `:deny` blocking `eval`, `load-string`, `load-file`, `load-reader`, `load`, `read`, `read-line`, `read-string`, `slurp`, `spit`, `alter-var-root`, `intern`, `ns-resolve`, `resolve`, `requiring-resolve`, `require`, `use`, `import`, `in-ns`, `ns`, `find-ns`, `all-ns`, `create-ns`, `remove-ns`, `alias`, `refer`, `agent`, `send`, `send-off`, `future`, `pmap`, `pcalls`, `pvalues`, `shutdown-agents`, `tap>`, `add-tap`, `remove-tap`, `file-seq`, `line-seq`.
  - Normalizes results to JSON/EDN-safe Clojure data (`sanitize`) and checks UTF-8 JSON size against `max-output-bytes` (`:code-mode/output-too-large`), raising typed `:code-mode/syntax` and `:code-mode/eval` errors via `kimun.kernel.err/raise`.
  - Binds `*out*` to `Writer/nullWriter` and `*in*` to an empty `StringReader` during SCI evaluation so user `println`/`read` cannot corrupt the worker stdio stream.

- `src/kimun/cli/code_mode_worker.cljc` (new, worker entrypoint):
  - Entry point `-main` (`bb -cp ... -m kimun.cli.code-mode-worker`): reads one EDN payload `{:code :cwd :env}` from stdin, wires the 10 read-only `sdk/*` adapters over `kimun.cli.main/run` (returning `:data` or raising `:code-mode/eval` carrying `:sdk-error`), evaluates via `kimun.surface.code-mode/eval-code`, and writes one EDN envelope to stdout.
  - Executes `main/run` inside a fresh daemon thread (`run-on-root-thread`) so Babashka host code (`proxy` in `kimun.host.lazy`) sees Babashka's root runtime context rather than the sandboxed SCI dynamic binding (keeping `proxy` disabled inside SCI user code).

- `src/kimun/cli/commands/code.cljc` and `src/kimun/cli/main.cljc` (new command group + registration):
  - Exposes `kimun code catalog` and `kimun code eval CODE` (accepting `--` before positional `CODE` so expressions starting with `-` are not parsed as options).
  - Spawns `bb -cp <java.class.path or src:resources> -m kimun.cli.code-mode-worker` via `java.lang.ProcessBuilder` without acquiring `/tmp/kimun-bb.lock`, passing through `env` and `KIMUN_POD`, draining stdout/stderr on daemon threads, and waiting up to `$KIMUN_CODE_MODE_TIMEOUT_MS` (default `5000` ms).
  - On timeout, terminates all descendants via `ProcessHandle.descendants()` (`iterator-seq` + `.destroyForcibly`), destroys the worker with `.destroyForcibly` + `.waitFor`, and returns `:code-mode/timeout` (exit `3`).
  - Registered `"code"` in `kimun.cli.main/groups`, `group-specs`, and `usage`, and `"code-mode" 3` in `kimun.cli.errors/exit-by-namespace`.

- `src/kimun/surface/mcp.cljc` (updated):
  - Registered `kimun_code_catalog` (`:read-only true`, empty object schema) and `kimun_code_eval` (`:read-only true`, `:raw true`, required `"code"` string argument, `:argv` emitting `["code" "eval" "--" (get a "code")]`).
  - Updated `invalid-arguments` to skip the `option-like` leading-`-` guard only when a tool sets `:raw true` (preserving leading-`-` rejection on all existing tools while allowing expressions such as `(->> [1 2 3] (map inc))` in `kimun_code_eval`).

- Tests:
  - `test/kimun/surface/code_mode_test.cljc` (new): catalog invariants, `kimun.code` namespace pinning across calls and foreign caller `*ns*`, injected `sdk/*` adapters and grouping `:mutated` anchors by `:path`, sandbox rejection (`spit`, `slurp`, `java.io.File.`, `System/exit`, `babashka.process/shell`, `clojure.java.io/file`, `clojure.java.shell/sh`, `eval`, `load-string`, `read-string`, `load-file`, `alter-var-root`, `intern`, `ns-resolve`, `resolve`, `requiring-resolve`, `require`, `use`, `import`, `in-ns`, `ns`, `#=(slurp ...)`, `sdk/add`, `sdk/generate`, non-serializable values), syntax errors, and 64 KiB cap (including infinite `(range)`).
  - `test/kimun/cli/code_mode_mcp_test.cljc` (new): CLI `code catalog|eval` and usage errors, end-to-end `kimun mcp` queries over a temp git repo + store grouping `:mutated` anchors by `:path`, leading-`-` expressions, all 10 `sdk/*` calls, 64 KiB cap, sandbox rejection, read-only tree preservation, and `(while true)` hard timeout (`KIMUN_CODE_MODE_TIMEOUT_MS=500`) confirming zero lingering `code-mode-worker`/descendant processes and immediate `ping`, `kimun_code_catalog`, and `kimun_declare_read` responsiveness afterwards.
  - `test/kimun/cli/mcp_test.cljc` (updated): updated tool list (`13` tools) and argv coverage for `kimun_code_catalog` and `kimun_code_eval`.

## Observed Validation Results

All checks ran inside `/tmp/kimun-code-mode-wt` under `flock /tmp/kimun-bb.lock` with `KIMUN_POD=/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter` and `~/bin/memcap 3`:

1. `bb lint`:
   - `rings and docstrings ok: 114 files` (exit `0`).
2. `bb oracle`:
   - `9 rows, 0 mismatches` (exit `0`).
3. `./bin/kimun include check --format text`:
   - `ok: true`, `findings: {:declared-missing 0, :declared-not-in-store 0, :declared-not-tracked 0, :store-tracked 0, :store-undeclared 0, :tracked-undeclared 0}` (exit `0`).
4. Targeted 30-namespace `bb -e` test run (`kimun.surface.code-mode-test`, `kimun.cli.code-mode-mcp-test`, `kimun.cli.mcp-test`, plus 27 other namespaces across `kimun.surface.*` and `kimun.cli.*`, with an isolated `mktemp -d` `kimun.test.tmp` removed on exit):
   - `NAMESPACES: 30`
   - `Ran 242 tests containing 1880 assertions.`
   - `0 failures, 0 errors.` (`{:test 242, :pass 1880, :fail 0, :error 0, :type :summary}`, exit `0`).

## Limits / Notes

- Cold startup of a Babashka worker subprocess loading `kimun.cli.main` takes ~`0.65s` on this host (`~1.2-1.3s` end-to-end via `bin/kimun code eval`). `default-timeout-ms` is `5000` ms, leaving comfortable headroom; short `$KIMUN_CODE_MODE_TIMEOUT_MS` overrides (e.g. `500` ms) are intended for timeout enforcement tests and will time out queries slower than worker startup.
- In Babashka's GraalVM native-image, calling `.forEach` on `ProcessHandle.descendants()` with a Clojure function raises `MissingReflectionRegistrationError` for `java.util.function.Consumer`; `kill-process-tree!` iterates `(.iterator (.descendants ...))` with `iterator-seq` instead.
- `sdk/changed`, `sdk/seen`, and `sdk/health` wrap the corresponding `kimun stores` CLI commands and inherit their preconditions (e.g., `cli/no-store` without `.kimun/`, `git/not-a-repository` outside git, `cli/usage` if `changed` has neither `seen.edn` nor `:since`).
