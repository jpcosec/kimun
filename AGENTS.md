# AGENTS

Índice para agentes. No es autoridad ni guarda decisiones o estado: apunta a donde están. Si
algo de aquí contradice a lo que enlaza, vale lo enlazado.

1. **Qué manda:** la tabla de autoridad de [`docs/v2/README.md`](docs/v2/README.md).
2. **Principios:** [`docs/v2/principios.md`](docs/v2/principios.md).
3. **Arquitectura vigente:** la sección «Arquitectura vigente» de `docs/v2/README.md`; lo que se
   hace cumplir está en [`scripts/check_rings.clj`](scripts/check_rings.clj) (`bb lint`),
   [`formal/lean/`](formal/lean) (`bb lean`) y los tests.
4. **Estado y plan:** [`docs/v2/05-estado.md`](docs/v2/05-estado.md),
   [`docs/v2/drafts/plan-producto.md`](docs/v2/drafts/plan-producto.md) y
   [`docs/v2/12-ecosistema-y-pendientes.md`](docs/v2/12-ecosistema-y-pendientes.md).
5. **Trabajo ejecutable:** `desk/tasks/Board.md` y `deskops list tasks`.
6. **Cómo operar (máquina, ejecutores, desk, validación, commits):**
   [`docs/operacion-agentes.md`](docs/operacion-agentes.md).
7. **Evidencia de sesiones anteriores:** `runs/subagents/` y `runs/research/`.

## Reading order

1. `AGENTS.md` (this file)
2. `README.md`
3. `docs/v2/principios.md` — the eight principles adopted from the sldb spec (2026-11-28) and the
   criteria every piece is reviewed against; they govern over `00-nucleo.md` where the two differ.
   Then `docs/v2/00-nucleo.md` — the core of kimun in one page: what it is and must not stop being
4. `docs/v2/drafts/sesion-2026-11-15.md` — the owner's words (verbatim) that changed the frame;
   `docs/v2/drafts/diseno-declaraciones.md`, `diseno-evaluar.md` and `diseno-generar.md` — the
   coordinator's design drafts (declare, evaluate, generate): his choices, not owner decisions;
   `docs/v2/drafts/plan-producto.md` — the plan the owner approved on 2026-11-16, by stages, with
   its progress at the end
5. `docs/v2/README.md` — authority table and reading order (the drafts above are the
   current direction even though they are drafts)
6. `docs/v2/05-estado.md` — status and decisions
7. `docs/faq.md` — scope and what closes a task
8. `docs/v2/12-ecosistema-y-pendientes.md §1` — the backlog as a dependency graph; the working
   order is the plan's, and the rows are read through it. There are no priorities: pick work
   whose dependencies are met.
9. `desk/tasks/Board.md` and `deskops list tasks` — the work that can be executed now;
   `desk/drawer/tasks/` — the pending work that is not ready to be a task

Then the documents the task references. Always cite files by path when reporting to the owner.

## Direction in one paragraph

kimun sees, synthesizes and generates; it asks nothing of the sources, because reality lives
outside it. Declarations are Clojure that runs. Up to the file level git does the monitoring;
inside a file only what is anchored matters. As of 2026-12-14 this exists, with no store (the
old `.kimun/objects` store was retired on 2026-12-02): declarations under `kimun/`
(`declare read|add|anchors|terms|about|members|generate|preview`) with readers by class and
projections, packages and rings (`pkg`), RDF / SPARQL / SHACL / OWL RL through the semantic
adapter, action hooks and rules and SCXML lifecycles, git monitoring
(`stores changed|seen|sense|health|heartbeat`), the CLI, REPL, `serve`, `mcp` and Code Mode, and
code languages (Python/JS/TS/TSX/SQL) through the tree-sitter pod. `D-G` was answered on
2026-12-15 (G's operational value is a SHACL report, implemented); the G spec (`G1`) waits in the
drawer. What is not implemented is in `docs/v2/05-estado.md §1` and
`docs/v2/06-superficies-y-cli.md §6`.
**The owner's criterion of done (2026-11-16): kimun is the new core of sldb and ingests an
advanced project such as deskops.**
Do not implement anything that depends on an open
decision (`docs/v2/drafts/preguntas-abiertas.md`). Invariants no work may break: `bb lint` and `bb test` green, `bb oracle`,
`bin/kimun include check` clean. **Parity with sldb v1 is suspended** (owner, 2026-11-15): a
cut that changes behaviour on purpose retires or adjusts the parity test and says so. **Redoing
git is explicitly deferred**: do not keep building the file-level Merkle store or revisions as a
goal of its own (packs, the unreachable inventory, the journal and `docs status` were deleted on
2026-11-16).

Branches: `main` is the only line of work. Close a branch as soon as it is merged or abandoned,
after copying anything worth keeping to `runs/`. Evidence of past sessions is in `runs/research/`.

## Workers and memory

- Subagents run **only on opencode with the free DeepSeek flash** (`opencode run --pure -m
  opencode/deepseek-v4.1-flash-free`), no MCP except serena; **neither pi nor muse** (owner,
  2026-12-16: they bill). Claude only for a task that truly needs a Sonnet/Opus-level model. The
  rule and the desk reviewer profile live in `docs/operacion-agentes.md`. Briefs live in
  `~/.cache/coord-briefs/` and anything worth keeping is copied to `runs/`.
- Every `bb`/script call that may grow goes through `memcap` (`~/bin/memcap [GB] cmd…`, default
  3 GB). Two OOMs on 2026-10-08 took down the desktop; process large corpora one item at a time.
- **Several executors in parallel (one worktree each):** only one `bb` at a time on the whole
  machine, so every `bb` or `bin/kimun` call is
  `flock /tmp/kimun-bb.lock env KIMUN_POD=<main checkout>/pods/treesitter/target/release/pod-kimun-treesitter ~/bin/memcap 3 bb …`
  (`KIMUN_POD` points a worktree at the built pod, which lives only in the main checkout).
  Executors run targeted tests, never the whole `bb test`; the coordinator does.
- **A Babashka evaluator of our own must pin its namespace.** Babashka is `sci` inside, and
  `sci/eval-form` evaluates in the process's current namespace: a test can pass alone and fail
  in the suite (`runs/subagents/2026-11-16-evaluar/REPORT.md`, third round). Run the new
  namespaces together with about twenty others before reporting.
- **Do not delete with wildcards in temporary directories.** Make them with `mktemp -d` and
  delete the exact files you created.
- **An executor delivers its report once**, at the end, and stops; no second copy by another channel.
- **Never `git stash`** when worktrees exist: the stash is shared by all of them and two
  executors overwrite each other's changes. To compare against the old code, save a patch and a
  copy of `src/`, `git checkout -- src/`, run, and re-apply.

## Layers and the desk

- `kimun` is the data/document layer: a stable store (anchors and hashes of the environment;
  document trees live in a recomputable cache) plus the Markdown, models and query surfaces.
  The new path (declarations, `declare *`, `mcp`) does not use a store (only `declare anchors` reads the pointer `.kimun/seen.edn` if one is there).
  The graph (models, G layer) is meant to become a separate package (`12 §1`). `sldb` v1 and
  `kgdb` are frozen and superseded by it.
- **The desk is a `deskops` desk** (owner, 2026-11-16: «así desarrollamos el producto puro antes
  de hardcodearnos con el desk»): `desk/` is versioned; kimun the product does not depend on it. Tasks are created, edited, advanced and closed only with the
  `deskops` CLI; `deskops doctor` must stay healthy. A task is dispatchable only with an accepted
  cold-context review (`deskops review preflight <task>`, `deskops review dispose`,
  `deskops review status <task>`). Work that is not ready lives in the drawer and becomes a task
  with `deskops add task --from-drawer`.
- The desk kimun had until that day (atoms, primitives, routines, old tasks) is kept unedited in
  `docs/archive/desk-kimun-2026-11-16/`, as material for when kimun migrates an sldb desk.
- `kimun.include.edn` declares include rules without a legacy store (`bin/kimun include check`
  stays an invariant). The documents SLDB used to generate become projections over declarations.
- Work is executed by opencode subagents (see Workers and memory).

## Validation

- `bb lint` — the layer rules kernel < lib < ops < face over Polylith components/bases (`components/`, `bases/`; `docs/v2/19-polylith.md`), plus docstrings (`kimun.legacy.*` was retired).
- `bb test` — the suite (runs `lint` first).
- `bb oracle` — independent Python check of canonical bytes (needs Python 3).
- Implementation progress may only be claimed with test evidence under `runs/subagents/`
  and a commit.

## Commits

- One task, one commit; the message says what changed and why.
- Add the trailer used across this repository:
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Closeout requires the passing validation output in the run directory.
