#!/usr/bin/env python3
"""A small synthetic deskops desk, written by the deskops library itself (E1).

The E1 comparison ports a library, not a project's work: it never reads a real desk, its
`.sldb/` or its documents. This module writes a desk from nothing in a temporary folder:

- the deskops CODE is exported with `git archive HEAD deskops` (the package only: no `desk/`,
  no `.sldb/`), so `deskops init` finds no owner store to link and registers its models from
  the package;
- every document a deskops verb can write comes out of that verb (`init`, `add`, `edit`,
  `atoms crossroad`, `message send`, `review record|dispose`);
- the classes no verb writes (RunDoc, ViewDoc) are instances of the real model rendered by
  sldb (`sldb docs create`, or `sldb render` for the one document left outside `store.yaml`);
- the one file whose bytes no model would write (a tag the model validator drops) is edited
  with `sldb docs replace`, which keeps the text and re-validates the document.

Names and the timestamps the verbs accept are fixed. The timestamps a verb stamps by itself
(`sldb.at`, `created_at` of a receipt, the name of a sent message) vary between runs; the
comparison does not read them.
"""

from __future__ import annotations

import io
import os
from pathlib import Path
import subprocess
import tarfile
from typing import Any


DEFAULT_DESKOPS_REPO = Path("/home/jp/proyectos/SLDB_1/deskops")
DEFAULT_SLDB_PYTHON = Path("/home/jp/proyectos/SLDB_1/sldb/.venv/bin/python")

# What the corpus is built to contain, so a test can check the corpus itself before it checks
# the comparison. Paths are relative to the corpus root.
EDGE_CASES: dict[str, str] = {
    "missing_reference": "desk/tasks/task-delta-missing-dep.md",  # depends_on a task that does not exist
    "missing_reference_typed": "desk/tasks/task-gamma-uses-all.md",  # references TaskCodeDoc:task-missing-one
    "optional_field_absent": "desk/atoms/atom-parsers-own-their-grammar.md",  # no tags, no pointers
    "blank_line_in_frontmatter": "desk/reviews/task-alpha-base/owner-1.md",  # multi-line reason
    "tag_dropped_by_validator": "desk/reviews/task-synth-docs/preflight-1.md",  # workspace:desk
    "outside_store_lists": "runs/subagents/run-synth-untracked/run.md",  # rendered, never tracked
    "relation_doc": "desk/supersessions",  # RelationDocs written by `add atom --supersedes`
    "task_with_depends_atoms_references": "desk/tasks/task-gamma-uses-all.md",
}

TASK_TYPES = ("docs", "debug", "refactor", "decision", "aggregate", "external")

RUN_ALPHA = """\
id: run-synth-alpha
title: Alpha run
summary: Ran the alpha task.
task_id: task-alpha-base
role_id: role-synth-executor
kind: pi
run_dir: runs/subagents/run-synth-alpha
started_at: '2026-01-05T00:00:00Z'
ended_at: '2026-01-05T01:00:00Z'
outcome: success
tags:
- topic:layers
"""

RUN_ORPHAN = """\
id: run-synth-orphan
title: Orphan run
summary: Ran a task and a role that no longer exist.
task_id: task-gone
role_id: role-gone
kind: pi
run_dir: runs/subagents/run-synth-orphan
started_at: '2026-01-06T00:00:00Z'
outcome: failure
"""

RUN_UNTRACKED = """\
id: run-synth-untracked
title: Untracked run
summary: A run file nobody tracked in the store.
task_id: task-synth-debug
role_id: role-synth-executor
kind: pi
run_dir: runs/subagents/run-synth-untracked
started_at: '2026-01-07T00:00:00Z'
"""

VIEW = """\
id: synth-tasks
name: synth-tasks
title: Synthetic tasks
nodes:
- model: TaskDoc
description: Every task of the synthetic desk.
"""


def export_deskops_code(deskops_repo: Path, dest: Path) -> str:
    """Extract the `deskops` package of `deskops_repo`'s HEAD into `dest`; return the HEAD sha.

    Only the package directory leaves the repo: its desk and its store stay where they are.
    """
    head = subprocess.run(
        ["git", "-C", str(deskops_repo), "rev-parse", "HEAD"], capture_output=True, text=True, check=True
    ).stdout.strip()
    archive = subprocess.run(
        ["git", "-C", str(deskops_repo), "archive", "--format=tar", head, "deskops"], capture_output=True, check=True
    ).stdout
    dest.mkdir(parents=True, exist_ok=True)
    with tarfile.open(fileobj=io.BytesIO(archive)) as tar:
        tar.extractall(dest, filter="data")
    return head


RELATION_TYPES_DIR = Path("sldb") / "relation_types"


def declare_builtin_relation_types(root: Path) -> None:
    """Declare in `.sldb/store.yaml` the relation type documents sldb writes under `sldb/relation_types/`.

    `init_relations` writes one `reltype-<relation>` document per builtin relation type, but a store
    is declared in `store.yaml`: an undeclared file is a `stores build` failure. A real desk gets
    these entries from `sldb stores declare --write`; here only these paths are added, so the
    files the corpus leaves outside `store.yaml` on purpose stay outside.
    """
    store_yaml = root / ".sldb" / "store.yaml"
    text = store_yaml.read_text(encoding="utf-8")
    docs = sorted((root / RELATION_TYPES_DIR).glob("*.md"))
    if not docs:
        return
    block = "- model: RelationTypeDoc\n"
    start = text.index(block)
    paths_at = text.index("  paths:\n", start) + len("  paths:\n")
    entries = "".join(f"  - path: {RELATION_TYPES_DIR.as_posix()}/{doc.name}\n    name: reltype-{doc.stem}\n" for doc in docs)
    store_yaml.write_text(text[:paths_at] + entries + text[paths_at:], encoding="utf-8")


class _Runner:
    def __init__(self, root: Path, code: Path, python: Path, home: Path, payloads: Path) -> None:
        self.root, self.code, self.python, self.payloads = root, code, python, payloads
        self.env = {
            "PATH": os.environ.get("PATH", "/usr/bin:/bin"),
            "HOME": str(home),
            "PYTHONPATH": str(code),
            "TMPDIR": str(home),
            "LANG": "C.UTF-8",
            "TZ": "UTC",
            "GIT_AUTHOR_NAME": "synth",
            "GIT_AUTHOR_EMAIL": "synth@example.invalid",
            "GIT_COMMITTER_NAME": "synth",
            "GIT_COMMITTER_EMAIL": "synth@example.invalid",
            "GIT_AUTHOR_DATE": "2026-01-01T00:00:00Z",
            "GIT_COMMITTER_DATE": "2026-01-01T00:00:00Z",
        }
        self.log: list[list[str]] = []

    def _run(self, argv: list[str], shown: list[str]) -> str:
        self.log.append(shown)
        proc = subprocess.run(argv, cwd=self.root, env=self.env, capture_output=True, text=True, check=False)
        if proc.returncode != 0:
            raise RuntimeError(f"{' '.join(shown[:4])} failed (exit {proc.returncode}): {proc.stderr.strip() or proc.stdout.strip()}")
        return proc.stdout

    def deskops(self, *args: str) -> str:
        return self._run([str(self.python), "-m", "deskops", *args], ["deskops", *args])

    def sldb(self, *args: str) -> str:
        return self._run([str(self.python), "-m", "sldb", *args], ["sldb", *args])

    def git(self, *args: str) -> str:
        return self._run(["git", *args], ["git", *args])

    def payload(self, name: str, text: str) -> str:
        path = self.payloads / name
        path.write_text(text, encoding="utf-8")
        return str(path)


def generate(
    root: Path,
    *,
    code: Path,
    work: Path,
    python: Path = DEFAULT_SLDB_PYTHON,
) -> dict[str, Any]:
    """Write the synthetic desk in `root` (created empty) with the deskops package at `code`.

    `work` holds the isolated HOME and the payload files; it is the caller's to delete. Returns
    `{"commands": [...], "edge_cases": EDGE_CASES}`.
    """
    home = work / "home"
    payloads = work / "payloads"
    for d in (root, home, payloads):
        d.mkdir(parents=True, exist_ok=True)
    r = _Runner(root, code, python, home, payloads)
    store = ("--store", ".sldb", "--pythonpath", str(code))

    r.git("init", "-q", ".")
    r.git("commit", "-q", "--allow-empty", "-m", "empty")
    r.deskops("init", ".", "--id", "synth")

    # knowledge: a pill, two atoms (one with no optional fields), three ADRs, two crossroads
    r.deskops("add", "pill", "--root", ".", "--title", "Guardrail: Keep layers clean", "--summary", "Layers stay clean.",
              "--what", "Lower layers never import higher ones.", "--why", "Cycles hide.", "--when", "Always.",
              "--where", "src/", "--how", "Check imports.", "--how-not", "Do not re-export upward.", "--tags", "topic:layers")
    r.deskops("add", "atom", "--root", ".", "--title", "Layers never import upward", "--five-wh-one-plus", "what",
              "--answer", "A lower layer never imports a higher one.", "--tags", "topic:layers")
    r.deskops("add", "atom", "--root", ".", "--title", "Parsers own their grammar", "--five-wh-one-plus", "how",
              "--answer", "Each parser keeps its grammar beside it.")
    adr = ["--atom-type", "atom.adr", "--five-wh-one-plus", "why", "--decided-by", "owner", "--context", "Forces.",
           "--consequences", "Results.", "--alternatives", "Others.", "--tags", "topic:storage"]
    r.deskops("add", "atom", "--root", ".", "--title", "Use one store", "--answer", "One store keeps one truth.",
              "--decided-on", "2026-01-01", *adr)
    r.deskops("add", "atom", "--root", ".", "--title", "Use one store per desk", "--answer", "Each desk owns its store.",
              "--decided-on", "2026-01-02", "--supersedes", "atom-use-one-store", *adr)
    r.deskops("add", "atom", "--root", ".", "--title", "Name stores by repo", "--answer", "The name follows the repo.",
              "--decided-on", "2026-01-03", "--partial-supersedes", "atom-use-one-store-per-desk",
              "--superseded-section", "Context", *adr)
    r.deskops("atoms", "crossroad", "--root", ".", "synth", "--title", "Synth domain",
              "--content", "Everything synthetic hangs here.")
    r.deskops("atoms", "crossroad", "--root", ".", "synth.layers", "--title", "Layers", "--content", "Layering rules.")

    # tasks: one of each type, one with depends_on + atoms + references, one depending on nothing real
    task = ["--goal", "Do it.", "--scope", "Only this.", "--validation", "pytest"]
    r.deskops("add", "task", "--root", ".", "--title", "Alpha base", "--task-type", "task.code", *task)
    for t in TASK_TYPES:
        r.deskops("add", "task", "--root", ".", "--title", f"Synth {t}", "--task-type", f"task.{t}", *task)
    r.deskops("add", "task", "--root", ".", "--title", "Gamma uses all", "--task-type", "task.code",
              "--depends-on", "task-alpha-base", "task-synth-docs", "--atom", "atom-layers-never-import-upward", *task)
    r.deskops("edit", "task", "task-gamma-uses-all", "references",
              '["desk/atoms/atom-layers-never-import-upward.md", "https://example.org/spec", "TaskCodeDoc:task-missing-one"]',
              "--root", ".")
    r.deskops("edit", "task", "task-gamma-uses-all", "tags", '["topic:layers"]', "--root", ".")
    r.deskops("add", "task", "--root", ".", "--title", "Delta missing dep", "--task-type", "task.code",
              "--depends-on", "task-does-not-exist", *task)

    # registry, roles, runtimes, materializations
    r.deskops("add", "materialization", "--root", ".", "--title", "Layer guard test",
              "--source-atoms", "atom-layers-never-import-upward", "--target-kind", "test",
              "--target-identity", "tests/test_layers.py", "--intent", "Fail on an upward import.",
              "--validation", "pytest", "--tags", "topic:layers")
    r.deskops("add", "repository", "--root", ".", "--name", "synth-lib", "--path", "../synth-lib", "--status", "active",
              "--description", "A synthetic library.", "--tags", "system:synth", "--owns-paths", "src", "--owns-topics", "layers")
    r.deskops("add", "role", "--root", ".", "--name", "synth-executor", "--description", "Executes tasks.", "--kind", "pi",
              "--model", "some-model", "--tools", "read", "write", "--body", "# Synth executor\n\nDo the task.\n")
    r.deskops("add", "runtime-profile", "--root", ".", "--title", "Synth runtime", "--summary", "A runtime.",
              "--kind", "synthbin", "--binary", "synthbin", "--tags", "host:local")

    # inbox: a message sent to this desk and a note with a fixed date and no conversation
    r.deskops("message", "send", "--root", ".", "--title", "Question about layers", "--kind", "unclear",
              "Which layer owns the parser?")
    r.deskops("add", "inbox-note", "--root", ".", "--kind", "suggestion", "--sender-project", "other",
              "--target-project", "synth", "--title", "Rename the board", "--body", "Consider a shorter board name.",
              "--created-at", "2026-01-04T00:00:00Z")

    # reviews: a disposed owner receipt whose reason spans a blank line; a preflight receipt whose
    # file then carries `workspace:desk`, a tag ReviewDoc's validator drops (it restates
    # the model tag `workspace.desk.runs`)
    r.deskops("review", "record", "task-alpha-base", "--kind", "owner",
              "--reason", "Approved by the owner.\n\nSecond paragraph after a blank line.", "--root", ".")
    r.deskops("review", "dispose", "review-task-alpha-base-owner-1", "--verdict", "accepted", "--reason", "Looks right.",
              "--root", ".")
    r.deskops("review", "record", "task-synth-docs", "--kind", "preflight", "--operator", "Ana",
              "--evidence", "desk/tasks/task-synth-docs.md", "--reason", "Read the contract.", "--root", ".")
    r.sldb("docs", "replace", "desk/reviews/task-synth-docs/preflight-1.md", "--old", "tags: []",
           "--new", "tags:\n- workspace:desk\n- topic:layers", *store)

    # the classes no deskops verb writes: the real models, rendered by sldb
    r.sldb("models", "add", "sldb.models.notation.view_doc:ViewDoc", "--store", ".sldb")
    r.sldb("docs", "create", "--model", "ViewDoc", r.payload("view.yaml", VIEW), "-o", "deskops/data/views/synth-tasks.md",
           "--name", "synth-tasks", *store)
    r.sldb("docs", "create", "--model", "RunDoc", r.payload("run-alpha.yaml", RUN_ALPHA),
           "-o", "runs/subagents/run-synth-alpha/run.md", "--name", "run-synth-alpha", *store)
    r.sldb("docs", "create", "--model", "RunDoc", r.payload("run-orphan.yaml", RUN_ORPHAN),
           "-o", "runs/subagents/run-synth-orphan/run.md", "--name", "run-synth-orphan", *store)
    (root / "runs" / "subagents" / "run-synth-untracked").mkdir(parents=True, exist_ok=True)
    r.sldb("render", "deskops.models:RunDoc", r.payload("run-untracked.yaml", RUN_UNTRACKED),
           "runs/subagents/run-synth-untracked/run.md", "--pythonpath", str(code))

    declare_builtin_relation_types(root)

    r.git("add", "-A")
    r.git("commit", "-q", "-m", "synthetic desk")
    return {"commands": r.log, "edge_cases": dict(EDGE_CASES)}
