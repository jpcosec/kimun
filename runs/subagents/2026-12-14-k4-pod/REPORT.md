# K4 — supported tree-sitter pod for projects that vendor kimun

Branch `k4-pod` (worktree `/mnt/ssd/wt/kimun-k4`, from `origin/main`).
Problem: a project that vendors kimun's source (`bb vendor-update`) gets no
tree-sitter pod, so Markdown cannot be read (decision 13: Markdown only
through the pod). This delivers the supported way to get and locate the pod.

## The lookup order (one place, every reader)

`kimun.ports.interface.treesitter/lookup-pod` — deterministic order:

1. **(a)** `$KIMUN_POD`
2. **(b)** user cache `~/.kimun/pods/<kimun-version>/<platform>/pod-kimun-treesitter`
3. **(c)** checkout dev build `pods/treesitter/target/release/pod-kimun-treesitter`
4. **(d)** bundle `lib/` next to the running `bb` (`<dir of bb>/../lib/…`, normalized)

`kimun pod path` prints the resolution and every candidate with its
`:exists?`. When no pod exists, `:markdown/parser-unavailable` (and the
`:docs/parser-unavailable` cousins in `models`) still raises, now naming
every place looked (`:looked` in `:data`, all candidates in the message) and
the install command (`run \`kimun pod install\` …`).

Also fixed en route: a bare `bb` argv0 (PATH invocation) made the bundle
candidate a relative `../lib/…`; `bb-executable` now resolves via PATH when
the cmdline token is not an existing path.

## Install

`kimun pod install [--version V]` (`bases/cli/src/kimun/cli/commands/pod.cljc`
→ `kimun.ops.interface.pod` → `kimun.ports.interface.treesitter/install-pod!`):

- downloads `kimun-<version>-<platform>.tar.gz` (.zip on windows) and the
  release `SHA256SUMS` from `jpcosec/kimun` on GitHub — `gh` when present,
  else `curl -fL` (and `curl` also when `gh` fails, e.g. unauthenticated);
- verifies the bundle against `SHA256SUMS`, extracts it in a temp dir,
  verifies the extracted pod against the bundle `MANIFEST.edn`
  (`:pod :sha256`), and only then installs it (executable) at the cache
  path of step (b). Nothing is installed on a verification failure;
- typed failures (docs/v2/06 §1, `components/errors`): `:pod/usage` (6),
  `:pod/verify-failed` (3), `:pod/download-failed` /
  `:pod/unsupported-platform` and the rest of `pod/*` (7);
- `--version V` inside the group names the release: `kimun.cli.main`
  rewrites it to `--pod-version` before parsing (bare `--version` still
  prints the CLI version); the group is not forwarded to the resident;
- SDK/bb-callable for a vendoring project:
  `(kimun.ports.interface.treesitter/install-pod! {:version "…"})`
  (`:fetcher`/`:release-dir`/`:home`/`:cache-root` injectable).

## Tests (no network in tests)

- `components/ports/test/kimun/ports/treesitter_test.cljc` — lookup order
  env > cache > dev > bundle with temp dirs (each stage removed in turn);
  missing-pod message naming every place + hint; install from a local fake
  release dir and via an injected fetcher (asserts bundle + SHA256SUMS are
  fetched, in order); verification failures (SHA256SUMS mismatch, MANIFEST
  mismatch, missing pod, missing MANIFEST) install nothing;
  `:pod/usage`/`:pod/unsupported-platform`/`:pod/download-failed` typing.
- `bases/cli/test/kimun/cli/commands/pod_test.cljc` — `pod path` (found via
  `KIMUN_POD`, and not-found with candidates + hint), `pod install` into a
  temp home from a fake release, usage errors exit 6, and `--version`
  inside the group vs the CLI `--version`.

## Manual real-network install (evidence)

Temp `HOME` (`mktemp -d /tmp/k4home-XXXXXX`, since deleted), `KIMUN_POD`
unset, `./bin/kimun` from this worktree. Full outputs in
`manual-before.txt` / `manual-install.txt` / `manual-after.txt`.

`kimun pod path` before (nothing installed — note the bundle candidate is
now absolute):

```
candidates: [{:source "cache", :path "/tmp/k4home-JByXi7/.kimun/pods/2.0.0-alpha.2/linux-amd64/pod-kimun-treesitter", :exists? false} {:source "dev", :path "/mnt/ssd/wt/kimun-k4/pods/treesitter/target/release/pod-kimun-treesitter", :exists? false} {:source "bundle", :path "/home/robocop/lib/pod-kimun-treesitter", :exists? false}]
found?: false
hint: run `kimun pod install` or point KIMUN_POD at the pod executable (in a kimun checkout: `bb pod`)
path: nil
platform: linux-amd64
source: nil
version: 2.0.0-alpha.2
```

`kimun pod install` (real download of `v2.0.0-alpha.2`, verified against the
release `SHA256SUMS` and the bundle `MANIFEST.edn`):

```
asset: kimun-2.0.0-alpha.2-linux-amd64.tar.gz
hint: set KIMUN_POD to override the lookup, or see `kimun pod path`
path: /tmp/k4home-JByXi7/.kimun/pods/2.0.0-alpha.2/linux-amd64/pod-kimun-treesitter
platform: linux-amd64
sha256: ae1f8a23e2ae3baca74fc5ea9bb22dc6d3ae627af0b1c64862236e29625f93e0
version: 2.0.0-alpha.2
```

`kimun pod path` after + the installed pod answering (no `KIMUN_POD`):

```
found?: true        source: cache
path: /tmp/k4home-JByXi7/.kimun/pods/2.0.0-alpha.2/linux-amd64/pod-kimun-treesitter
"/tmp/k4home-JByXi7/.kimun/pods/2.0.0-alpha.2/linux-amd64/pod-kimun-treesitter"
{:languages ["markdown" "markdown-inline" "python" "clojure" "javascript" "typescript" "tsx" "sql" "yaml"], :pod "pod-kimun-treesitter", :tree_sitter "0.26", :version "0.1.0"}
[{:end_byte 5, :end_point [1 0], :start_byte 0, :start_point [0 0], :type "atx_heading"} {:end_byte 11, :end_point [3 0], :start_byte 6, :start_point [2 0], :type "paragraph"}]
```

## Gates

- `~/jdk/bin/java -jar ~/poly/poly.jar check` → `OK`
- `bb lint` (runs inside `bb test`) → `rings and docstrings ok`, `versions ok`
- targeted `bb test` (one `bb` at a time under `flock /tmp/kimun-bb.lock`,
  `KIMUN_POD` pointed at the main checkout's dev pod):
  `treesitter-test pod-test main-test errors-exit markdown …` →
  61 tests / 806 assertions, 0 failures; `selector parse_contract` →
  11 tests / 86 assertions, 0 failures. (A `projection-test` SHACL failure
  seen initially was the worktree missing the git-ignored
  `adapters/semantic/.venv`; with it linked from the main checkout it
  passes — pre-existing environment difference, not this change.)
- `bb oracle` → `14 rows, 0 mismatches`
- `./bin/kimun include check` → `:ok true`, all findings 0

## Files

- `components/ports/src/kimun/ports/treesitter.cljc` (+ interface): lookup
  (`lookup-pod`, `resolved-pod`, `cache-pod-path`, `pod-platform`,
  `kimun-version`, `missing-pod-message`, `unavailable-data`),
  `install-pod!` with typed failures, `sha256-file`.
- `components/ops/src/kimun/ops/pod.cljc` (+ interface): ring-3 wrapper the
  CLI face calls (a face may not require `ports` directly).
- `bases/cli/src/kimun/cli/commands/pod.cljc`, `main.cljc` (group, usage,
  `--version` rewrite), `specs.cljc` (`:pod-version`), `client.cljc`
  (`pod` not forwardable).
- `components/errors/.../errors.cljc`: `:pod/usage` 6, `:pod/verify-failed` 3,
  `:pod/download-failed`/`:pod/unsupported-platform` 7, namespace `pod` 7.
- `components/markdown/{blocks,cst_ast}.cljc`,
  `components/models/{selector_cst,parse_contract}.cljc`: parser-unavailable
  now carries `:looked`/`:hint` from the one lookup.
- Docs: `docs/v2/06` (pod group + exit table), `docs/v2/08` (lookup order,
  vendoring, `--without-pod` note), `docs/v2/18` (consumer contract: a
  project that vendors kimun runs `kimun pod install` or sets `KIMUN_POD`),
  `README` install section.
