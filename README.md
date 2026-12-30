# kimun

**kimun sees, synthesizes and generates.** The name is Mapudungun (*kimün*, knowledge).

- Knowledge is propositions `(R A B)` in context, written as Clojure that runs
  (`docs/v2/00-nucleo.md`). Things mean by their relations.
- Reality lives in the sources (documents, code), not in kimun. kimun asks nothing of them:
  it **sees** them (up to the file level it uses **git**; inside a file it watches only what is
  anchored), **synthesizes** a graph of propositions, and **generates** (materializes) documents
  and answers from that graph.
- Redoing git (file-level monitoring of its own) is explicitly deferred; kimun uses git for it.

Owner's words, from `docs/v2/drafts/sesion-2026-11-15.md`: «Kimun solo ve, sintetiza y genera, no
debería exigir nada al resto.»

## Status

**kimun is still being re-architected, and it already ships an executable bundle: `v2.0.0-alpha.3`
(2026-12-16, five platform bundles with their pods; `v2.0.0-alpha.2` was 2026-12-13 and
`v2.0.0-alpha.1` was 2026-12-12, both superseded).** The direction is the one
above; the plan, in stages, is `docs/v2/drafts/plan-producto.md` (approved by the owner on
2026-11-16; its last section says how far each stage is). What works today, in two blocks.

**Store-free declarations, projections & monitoring**:

- Declarations in Clojure under `kimun/`: `declare read` evaluates them (isolated, with `sci`)
  into propositions `(R A B)`. A context is the file's `ns`; contexts `:require` each other to
  share relations.
- Readers & projections by class: `(reading ...)` and `(def-projection ...)` with SHACL shapes;
  `fields get|set` and `extract|render|validate` read/write projection-linked Markdown files directly.
- `declare add` appends one form to a declaration file and `declare remove --to FILE 'FORM'` takes
  that same top-level form out again (both verify the project still evaluates; git keeps the history).
- `declare anchors [--since COMMIT]` resolves the `(at …)` anchors of declarations against the
  files; git says which files changed, and only those are opened.
- Sensor & health: `stores seen [--set COMMIT]` (`.kimun/seen.edn` pointer only), `stores changed`,
  `stores sense`, `stores health`, and `stores heartbeat`.
- Asking & querying: `declare terms`, `declare about TERM | --path PATH | --proposition ID`, `declare members 'PATTERN'`,
  `kimun eval`, `kimun sparql`, `kimun pkg check|list|new`, and `kimun serve` (HTTP API).
- `kimun mcp`: an MCP server over stdio exposing the `declare`, `stores`, `code`, `eval`, `plugins` and `types` commands as tools.
- The contextual `G` layer waits for owner decision `D-G`; its capabilities (`docs/v2/tests/wittgenstein-manifest.md`) are not yet implemented.

The previous content-addressed `.kimun/` store (`kimun.legacy.*`, `stores init`, `docs *`, `models *`,
`find`, `edges`, `graph`, `semantic`, `include build`) has been retired. Who decided what: the direction
is the owner's words (`docs/v2/drafts/sesion-2026-11-15.md`). `diseno-declaraciones.md`,
`diseno-evaluar.md` and `diseno-generar.md` (same folder) are drafts by the coordinator: his choices,
not owner decisions.

## Install

`v2.0.0-alpha.3` is published as a GitHub release (2026-12-16; five platform bundles with their
pods; `v2.0.0-alpha.2` came on 2026-12-13 and `v2.0.0-alpha.1` on 2026-12-12, both superseded) from
`.github/workflows/release.yml` (tag `v*` → pod matrix → `bb lint`/`test`/`oracle` → reviewer
in `environment: release`). Since 2026-12-13 the workflow also runs `python/tests`; the Python
wrapper (`python/kimun`, `docs/v2/18 §6`) talks to the CLI and `serve` by subprocess.
From a checkout, `bin/kimun` is a development launcher (needs `bb` ≥ 1.13 on PATH, Java and the
Clojure CLI for its service, and the
tree-sitter pod built with `bb pod` for the tree-sitter parser).

`bb release --local-bb --platforms linux-amd64` builds a local bundle
(`dist/kimun-<ver>-linux-amd64.tar.gz`: `bin/kimun`, `lib/bb`, `lib/kimun.jar` (the client),
`lib/kimun-service.jar` (the service), `lib/pod-kimun-treesitter`, `MANIFEST.edn` with the sha256
of the packed pod). Building it needs the pod (`bb pod`) and the Clojure CLI; running it needs Java
(`docs/v2/08 §4`). It is not a distribution channel. Only **linux-amd64** is built and tested. A bundle
never carries another platform's pod: without a pod compiled for its platform the build fails,
unless `--without-pod` asks for a bundle with no pod (declared in `MANIFEST.edn`). Since
2026-12-01 Markdown is read only with the pod (decision 13, `docs/v2/04 §11.2`), so a bundle
without it cannot read Markdown (`markdown/parser-unavailable`). The other platforms and the
Windows launcher (`bin/kimun.cmd`) are built by the release workflow but have not been run
here (only linux-amd64 is smoke-tested). `release.edn` still has `:pods … :sha256 nil`: the
alpha.2 pods shipped as release assets, but their hashes were not pinned in `release.edn`.

If your project **vendors** kimun's source (no bundle `lib/`, no dev build), Markdown still
needs the pod: run `kimun pod install` once — it downloads the release bundle for your
platform, verifies it against the release `SHA256SUMS` and the bundle `MANIFEST.edn`, and
installs only the pod into `~/.kimun/pods/<version>/<platform>/` — or point `KIMUN_POD` at a
pod yourself. `kimun pod path` prints which pod the lookup resolves (`KIMUN_POD` → user cache
→ checkout dev build → bundle `lib/`) and why. From your own `bb` task the same install is
`(kimun.tree-sitter.interface/install-pod! {})`.

## A project that already exists

There is no `init`: a kimun project is the `kimun/*.clj` files you write in it. Before writing
anything you can already ask, from the project directory (git is used when there is one):

```bash
kimun declare members 'docs/**/*.md'          # which files a pattern reaches
kimun grep 'TODO' --glob '**/*.md' --limit 5  # search their contents
```

The first file declares one relation and a reader that emits it from the documents. This one
records which files each Markdown document names between backticks:

```bash
mkdir -p kimun
cat > kimun/project.clj <<'EOF'
(ns project "What the documents of this project say about its files.")
(relation mentions "The document A names the file B.")
(reading (files "**/*.md")
  (fn [{:keys [path text]}]
    (doseq [[_ file] (re-seq #"`([\w.-]+(?:/[\w.-]+)+\.\w+)`" text)]
      (mentions (files path) (files file)))))
EOF
kimun declare read --format text                              # :summary says how many documents it read
kimun declare about --path scripts/build.sh --format text     # which documents name this file
kimun graph find build --format text                          # the files a word reaches
```

Change `scripts/build.sh` to a path your documents name. `kimun help start` and
`kimun declare --help` (any group or command) say the rest.

## Five-minute tour

Declarations, no store. A minimal project with one commit (needs `bb` ≥ 1.13; `kimun` stands
for this checkout's `bin/kimun`, run from the project directory):

```bash
mkdir -p kimun docs && git init -q .
printf '# Spec\n\n## Cache\n\nThe cache is derived and may be deleted.\n' > docs/spec.md
cat > kimun/base.clj <<'EOF'
(ns base "Relations every context of this project can use.")
(relation isa "A is an instance of the class B.")
(relation anchors "A is the text that B stands on.")
(relation decides "A is a decision about B.")
EOF
cat > kimun/decisiones.clj <<'EOF'
(ns decisiones "Decisions of the project." (:require [base :refer [isa anchors decides]]))
(isa (files "docs/**/*.md") Doc.spec)
(anchors cache-decision (at "docs/spec.md" ["Spec" "Cache"]))
(decides cache-decision Cache)
EOF
git add -A && git commit -qm init

kimun declare read --format text                   # three propositions, each with file and line
kimun declare anchors --since HEAD --format text   # the anchor is :anchored; no file was opened
sed -i 's/may be deleted/can be deleted/' docs/spec.md
kimun declare anchors --since HEAD --format text   # now :mutated: git said it changed, kimun opened it
kimun declare about Cache --format text            # what the declarations say about a term
kimun declare add --to kimun/decisiones.clj '(decides cache-decision Spec.format)' --format text
```

Also `declare terms`, `declare about --path docs/spec.md` and `declare members 'docs/**/*.md'`.
That tour is a script: `scripts/tour_mutation.sh` runs it end to end on a fresh temporary
project and stops at the first step that fails (`KIMUN_BIN=/path/to/kimun` to try another
binary, `KEEP=1` to keep the project). It is green on the published bundle and on this
checkout's `bin/kimun`; the session is in `runs/subagents/2026-12-13-tour/transcript.txt`,
and the earlier one it replaces in `runs/subagents/2026-11-16-docs-al-dia-2/tour.txt`. Every
command prints one envelope (`--format json|edn|text`) and exits with a documented code;
`bin/kimun --help` lists every group.

Monitoring with git (`.kimun/seen.edn` is the optional git-commit pointer):

```bash
kimun stores seen --set HEAD            # record the "looked up to this commit" pointer
kimun stores changed                    # git diff since pointer + anchors on changed paths
kimun stores sense --once --format text # certainty + consequences + git changes
kimun stores health --format text       # verdict: ok | degraded | needs-human
```

`fields get|set` works on a document that has a `(def-projection ...)`; the tour's
`docs/spec.md` is plain Markdown, so it has no fields.

## Build and test

```bash
scripts/test_jvm.sh               # whole suite, on the JVM
bb lint && bb test && bb oracle   # code rules, CLI client and script tests, canonical-bytes oracle (needs Python 3)
bb test-python                    # Python tests under tests/ (e.g. scripts/deskops_compare.py)
```

## Read next

- `docs/v2/drafts/plan-producto.md` — the approved plan, by stages, with its progress; `docs/v2/drafts/sesion-2026-11-15.md` — the owner's words
- `docs/v2/drafts/diseno-declaraciones.md`, `diseno-evaluar.md`, `diseno-generar.md` — the coordinator's design drafts (declare, evaluate, generate)
- `docs/v2/README.md` — authority table and reading order for the direction docs
- `docs/v2/05-estado.md` — current status and decisions
- `docs/v2/06-superficies-y-cli.md` — the CLI inventory and the envelope/exit-code contract
- `docs/v2/tests/wittgenstein-manifest.md` — inclusion manifest (`C01–C28`, Wittgenstein `W1`/`W2`) and current status
- `docs/guia-wiki.md` — how to declare a Markdown wiki: what each section claims, and what contradicts what
- `docs/faq.md` — scope and how to read "desk" here

## Layout

- `components/`, `bases/` — Polylith bricks; `clojure -M:poly info` lists them, `clojure -M:poly deps` shows who uses whom
- `bases/{cli,service,http,mcp}/` — the faces as Polylith bases (no interface namespaces): `kimun.cli.*` (the client), `kimun.service.*`, `kimun.http.*` (incl. the `serve` entry), `kimun.mcp.*` (pure handler + stdio entry)
- `projects/cli/`, `projects/service/` — what a bundle packs: the client jar and the service jar; `projects/kimun/` holds every brick, for the tests; the root `development` project (bb.edn/deps.edn paths) is the dev assembly
- `projects/kimun/test/`, `test/fixtures/` — repo-wide tests; fixtures and golden envelopes
- `scripts/` — `check_code.clj` (lint), `canon_oracle.py` (oracle, Python 3), `release.clj` (bundles)
- `pods/treesitter/` — the tree-sitter pod (Rust; `bb pod`)
- `release.edn` — pinned Babashka version, platform matrix and asset digests
- `kimun.include.edn` — what this repo versions in git
- `kimun/` (and `kimun/packages/` in a project) — declaration files and packaged ontologies/projections
- `docs/v2/` — direction (highest authority)
- `desk/` — tracked desk sources
- `runs/` — execution evidence

## Lineage

Cloned from `jpcosec/sldb` branch `refactor-target` (history preserved). Three things carry
the word "knowledge" around here; they are distinct (`docs/v2/08 §0`):

| name | what | repo |
|---|---|---|
| `kimun` | this product, binary `kimun`; successor of `sldb` v1 and `kgdb` | `jpcosec/kimun` |
| `pron` | the provenance knowledge base and the Python evaluator over `.sldb` v1 + kgdb, in one package (pip `pron`); alive, imported by `kinesis` | `jpcosec/pron` |
| `knowledge` | frozen: the July 2026 file-based CLI only | `jpcosec/knowledge` |

`sldb` v1 and `kgdb` are frozen (`v1-frozen`). License: MIT.
