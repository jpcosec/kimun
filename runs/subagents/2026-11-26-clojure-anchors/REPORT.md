# Structural Clojure anchors

Task: `task-resolver-anclajes-estructurales-de-clojure`. Worktree:
`/tmp/kimun-clojure-anchors-wt` only. Nothing was committed; `desk/` and `main`
were not edited.

## Result

`declare anchors` now resolves a Clojure definition with a selector on a
`.clj`/`.cljc` path:

```clojure
(at "src/kimun/kernel/canon.cljc" {:defn "digest"})
```

The anchor kind is `:definition`. The selector is exactly one key, `:defn`,
with a non-blank string. A malformed selector is `declare/bad-locator` with the
declaration's `:file` and `:line`.

Selection (`kimun.surface.clojure-anchors`) walks only the direct children of
the tree-sitter root and accepts a `list_lit` whose operator is `defn`, `defn-`
or `defmacro`. The name is the `sym_name` of the next symbol, so metadata on the
name (`(defn ^:private foo …)`) does not change it. Discarded (`#_`), quoted
(`'…`), reader-conditional (`#?`, `#?@`) and nested forms are excluded. A
metadata wrapper around the whole direct list is supported and its exact text
is what gets hashed.

Each definition carries:

- `:lines [start end)` from the node's points, 0-based and end-exclusive;
- `:bytes [start end)` from the pod;
- `:hash` = `kimun.kernel.canon/digest` of the exact definition text;
- `:locator {:defn "name"}` and `:form` (`"defn"`, `"defn-"`, `"defmacro"`).

The whole file is encoded as UTF-8 once per `definitions` call, then every
definition slices the shared byte array. CLJS uses `TextEncoder`/`TextDecoder`
when available and the existing Node helper only as a fallback; it never
silently treats UTF-8 byte offsets as character indexes. Tests cover Unicode
before a definition and Unicode inside its body.

States (`kimun.surface.declared-anchors`):

- movement: same exact form at another place -> `:anchored`, new `:lines`;
- body edit: same name, different exact text -> `:mutated`, new hash and lines;
- deletion under `--since` -> `:missing` with `:before`;
- duplicate definitions -> `:ambiguous`, only `:candidates` (each with
  `:locator`, `:lines`, `:hash`), and no top-level `:hash`/`:lines` that would
  arbitrarily mark the first one;
- duplicate definitions already at `--since` -> `:unknown` with
  `:reason :ambiguous-at-since`; no baseline is picked;
- a path git does not report changed stays `:anchored`, `:opened false`.

Parsed definitions are memoized per path and side (`now`/`then`), like the
Markdown anchors, so several declared anchors against one file parse it once.

## Grammar compatibility (steering decision)

The delivery uses the published **`tree-sitter-clojure-orchard =0.2.9`** crate,
not `tree-sitter-clojure =0.1.0` directly. The compatibility finding:

- `tree-sitter-clojure` 0.1.0 depends on `tree-sitter` 0.25, while
  `tree-sitter-md` 0.5.3 depends on `tree-sitter` 0.26; both specify
  `links = "tree-sitter"`, so Cargo refuses the graph.
- `tree-sitter-clojure-orchard` 0.2.9 depends only on `tree-sitter-language`
  0.1; its `tree-sitter` 0.26.12 entry is a **dev-dependency**. It therefore
  shares the pod runtime with no links conflict.
- Its CST uses the same node kinds as the older crate
  (`list_lit`, `sym_lit`, `sym_name`, `meta_lit`, `old_meta_lit`, `dis_expr`,
  `quoting_lit`, `read_cond_lit`, `splicing_read_cond_lit`), which is what the
  selector tests against.

No vendored parser or local crate patch remains. `Cargo.toml` adds
`tree-sitter-clojure-orchard = "=0.2.9"` and `Cargo.lock` pins it to 0.2.9
with its registry checksum, leaving the rest of the lock unchanged.

The Clojure language is registered in the pod's existing `parse-lang`
(`"clojure"`, aliases `"clj"` and `"cljc"`), and `kimun.host.treesitter` now
exposes the thin `parse-lang` wrapper.

**A rebuilt pod is required.** A pod compiled before this change reports only
Markdown/Python and cannot resolve `{:defn "name"}`. Build with
`cargo build --release --locked` (or `bb pod`) and point `KIMUN_POD` at that
binary, or install it in the bundle.

## Files

- `src/kimun/surface/clojure_anchors.cljc` (new): selector, CST selection,
  exact text/hash, half-open lines, duplicate resolution helper.
- `src/kimun/surface/declared_anchors.cljc`: validates the selector, adds
  `:definition` state comparison, memoized definition parsers per path/side.
- `src/kimun/host/treesitter.cljc`: `parse-lang` wrapper.
- `pods/treesitter/Cargo.toml`, `pods/treesitter/Cargo.lock`: orchard 0.2.9.
- `pods/treesitter/src/main.rs`: registers the Clojure language and reports it
  from `version`.
- `test/kimun/surface/clojure_anchors_test.cljc` (new): selection/exclusions,
  metadata, exact hashes/lines, Unicode before/inside, selector validation,
  movement/edit/deletion/duplicate/baseline-ambiguity, parse memoization.
- `README.md`, `pods/treesitter/README.md`,
  `docs/v2/06-superficies-y-cli.md`, `docs/v2/drafts/diseno-evaluar.md`: the
  selector, states and rebuild requirement.

The coordinator extended `prototypes/kimun-web/e2e/bridge-anchorings.spec.js` to verify the exact highlighted definition next to a whole-file anchor.

## Evidence

All BB commands ran under the global lock and `memcap 3`, with
`KIMUN_POD=/tmp/kimun-clojure-anchors-wt/pods/treesitter/target/release/pod-kimun-treesitter`:

- `runs/subagents/2026-11-26-clojure-anchors/cargo-build.txt`:
  `cargo build --release --locked` -> `Finished release ...`.
- `runs/subagents/2026-11-26-clojure-anchors/bb-lint.txt`:
  `rings and docstrings ok: 115 files`.



## Coordinator verification

- `bb-full.txt`: 137 namespaces, 1126 tests and 10878 assertions, no failures or errors.
- `bb-targeted-final.txt`: 19 tests, 212 assertions, no failures or errors, including the strict selector arity guard added after the full runner loaded its namespaces.
- `oracle.txt`: 9 rows, no mismatches. `include.txt`: clean.
- Web: 48 Vitest tests, Vite build and all 9 Chromium journeys, including the structural Clojure anchor. Full browser log in `playwright.txt`.
- After rebasing onto `0d5bb760`, the anchor, generate and MCP suites passed 39 tests and 649 assertions. Output in `bb-targeted-rebased.txt`.
