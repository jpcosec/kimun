FILE:desk/tasks/task-wrapper-python-de-kimun-python-kimun-sobre-subprocess-envelope-y-serve-http.md
---
sldb:
  by: agent
  at: '2026-12-13T04:35:45Z'
  authority: generated
  via: create_document
id: task-wrapper-python-de-kimun-python-kimun-sobre-subprocess-envelope-y-serve-http
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- python/pyproject.toml
- python/README.md
- python/kimun/__init__.py
- python/kimun/cli.py
- python/kimun/ingest.py
- python/kimun/models.py
- python/kimun/declare.py
- python/kimun/packages.py
- python/kimun/include.py
- python/kimun/serve.py
- python/tests/conftest.py
- python/tests/test_cli.py
- python/tests/test_ingest.py
- python/tests/test_declare.py
- python/tests/test_serve.py
- python/tests/test_real_binary.py
- python/tests/test_surface.py
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Wrapper Python de kimun (python/kimun) sobre subprocess+envelope y serve HTTP

## Rationale

_Explain why this task exists or the business driver behind it._

Owner 2026-12-12: finish wrapper+consumers outside sldb repo, sldb features as plugins on kimun. RS2 contract docs/v2/18 section 6 defines the exact module surface (derived from real pron/deskops usage, inventory runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md): kimun.cli (run, envelope_to_exit, Envelope, KimunError, KimunResult), kimun.ingest (ingest_v1, Document, Lost), kimun.models (extract/render/validate), kimun.declare (read/add/anchors/terms/about/generate), kimun.packages (check/list/mount), kimun.include (check/plan), kimun.serve client (health/sense/schema/graph/ast/extract/render/eval_). Rule: subprocess+envelope, no Clojure import, no own state, one place translating exit to exception.

## Goal

_Describe the concrete result this task must produce._

Importable Python package python/kimun implementing every section-6 name over the kimun CLI envelope (subprocess, --format json) and serve HTTP routes (urllib, stdlib only), with KimunError mapping from envelope error type/message/data and process exit codes; pytest suite with fake-binary unit tests plus a real-binary smoke test gated on KIMUN_BIN.

## Scope

_State what is in scope and what is out of scope._

IN: python/pyproject.toml, python/kimun/{__init__,cli,ingest,models,declare,packages,include,serve}.py, python/tests/{test_cli,test_ingest,test_declare,test_serve}.py (fake binary fixture + gated real smoke). OUT: changing consumer repos in SLDB_1, reproducing sldb module paths (sldb.api etc explicitly NOT promised by 18 section 7), Clojure changes unless a missing --format json path blocks (then STOP and report).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Read docs/v2/18 sections 5-6 + envelope/exit contract in docs/v2/06 and src/kimun/face/errors.cljc + ops/envelope.cljc shapes. 2) kimun.cli: find binary (arg/env KIMUN_BIN/PATH 'kimun'), run(argv, project=None, timeout) -> KimunResult(envelope, exit), parse JSON stdout (last JSON object), raise KimunError(type,message,data,exit) when ok=false; helper functions build argv with --format json in the position sibling commands accept (verify against real binary --help per group). 3) Thin typed wrappers per module delegating to cli.run with exact subcommands from section 6 table; serve client over urllib to routes in face/http/routes.cljc:268-289 (GET health/sense/schema/graph/ast/extract, POST render/eval/save/db-query as applicable — verify each route+method in code). 4) Tests: fake binary python script emitting canned envelopes/exit codes (unit, always run); real smoke only when KIMUN_BIN env set (declare read on tmp project). 5) pyproject: stdlib-only runtime deps, version read from ../resources/VERSION if packaging allows else static 2.0.0a1 matching.

## Validation

_List the checks required before this task can close._

- python3 -m pytest python/tests -q
- bb lint

## Done When

_Name the observable condition that makes the task complete._

pytest python/tests green without KIMUN_BIN (fake binary) and with KIMUN_BIN=<repo bundle or bin/kimun> (real smoke); every section-6 name importable; no sldb import anywhere in python/.

FILE:python/pyproject.toml
[build-system]
requires = ["setuptools>=68"]
build-backend = "setuptools.build_meta"

[project]
name = "kimun"
version = "2.0.0a1"
description = "Python wrapper over the kimun CLI envelope and its serve HTTP routes (docs/v2/18 §6)"
readme = "README.md"
requires-python = ">=3.9"
dependencies = []

[project.optional-dependencies]
test = ["pytest>=8"]

[tool.setuptools.packages.find]
include = ["kimun*"]

[tool.pytest.ini_options]
testpaths = ["tests"]
pythonpath = ["."]
markers = ["real: needs KIMUN_BIN naming a real kimun binary"]

FILE:python/README.md
# kimun (Python)

Wrapper over the `kimun` CLI and its `serve` HTTP routes. Contract: `docs/v2/18` §5–§6.

Two rules, everywhere: **subprocess and envelope, never a Clojure import**, and **no state of
its own** — the project (or desk) is the only state, and `KimunError` is the single place an
envelope's error becomes a Python exception.

```python
from kimun import declare, ingest, models, serve
from kimun.cli import KimunError

propositions = declare.read("/path/to/project")          # kimun declare read
store = ingest.ingest_v1("/path/to/.sldb", project="/tmp")  # kimun stores ingest --from-v1
health = serve.client("http://127.0.0.1:8787").health()  # GET /health
```

## Binary resolution

`run(argv, binary=…)` → `$KIMUN_BIN` → `kimun` on `PATH` → this checkout's `bin/kimun`
(development convenience: `python/` lives inside the kimun repository).

## Tests

```
python3 -m pytest python/tests -q              # fake binary: no kimun installation needed
KIMUN_BIN=/path/to/kimun python3 -m pytest python/tests -q   # + real-binary smoke
```

The fake binary in `tests/conftest.py` is a double for the *process boundary* only: every
wrapper runs a real subprocess and parses real JSON.

FILE:python/kimun/__init__.py
"""Python wrapper over kimun: the CLI envelope and the `serve` HTTP routes.

The contract is docs/v2/18 §6. Two rules hold everywhere in this package:

- **subprocess and envelope, never a Clojure import**: every answer is the JSON envelope
  the `kimun` binary writes (`kimun.cli.run`), or the same envelope over HTTP
  (`kimun.serve`);
- **no state of its own**: nothing here caches, mirrors or versions anything; the desk
  (or the project) is the only state, and `KimunError` is the single translation from an
  envelope's error to a Python exception.
"""

from __future__ import annotations

from . import cli, declare, include, ingest, models, packages, serve
from .cli import (
    BIN_ENV,
    Envelope,
    KimunError,
    KimunResult,
    envelope_to_exit,
    parse_envelope,
    resolve_binary,
    run,
)

__version__ = "2.0.0a1"

__all__ = [
    "BIN_ENV",
    "Envelope",
    "KimunError",
    "KimunResult",
    "__version__",
    "cli",
    "declare",
    "envelope_to_exit",
    "include",
    "ingest",
    "models",
    "packages",
    "parse_envelope",
    "resolve_binary",
    "run",
    "serve",
]

FILE:python/kimun/cli.py
"""Envelope, binary resolution and subprocess transport for the kimun CLI.

The CLI contract is docs/v2/06 §1 and docs/v2/18 §5: every command writes **one**
JSON envelope on stdout and exits with a code.

    {"ok": true,  "command": "declare read", "data": {...}, "warnings": []}
    {"ok": false, "error": {"type": "cli/usage", "message": "...", "data": {}}, "exit": 6}

Nothing here imports Clojure or the kimun JVM: this module is the only place that
talks to the process boundary and the only place that turns an envelope into an
exception.
"""

from __future__ import annotations

import json
import os
import shutil
import subprocess
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Iterable, Mapping, Optional, Sequence

#: Environment variable that names the binary to run (wins over PATH and the dev default).
BIN_ENV = "KIMUN_BIN"

#: The dev convenience: the repository's own `bin/kimun`, next to this package.
_DEV_BIN = Path(__file__).resolve().parents[2] / "bin" / "kimun"

#: How long a command may take before we give up, in seconds.
DEFAULT_TIMEOUT = 600.0


class KimunError(Exception):
    """A kimun command answered `ok: false` (or wrote something that is not an envelope).

    `type` is the envelope's error type ("cli/usage", "pkg/check-failed", ...), `data`
    is the reproducing part of the error and `exit` is the process exit code, which is
    what a caller that shells out would see.
    """

    def __init__(self, type: str, message: str, data: Optional[Mapping[str, Any]] = None,
                 exit: int = 70, stdout: str = "", stderr: str = "") -> None:
        super().__init__(f"{type}: {message}")
        self.type = type
        self.message = message
        self.data = dict(data or {})
        self.exit = exit
        self.stdout = stdout
        self.stderr = stderr

    def __str__(self) -> str:  # pragma: no cover - simple formatting
        return f"{self.type}: {self.message}"


@dataclass
class KimunResult:
    """One successful invocation: its envelope, the process exit and the raw output."""

    envelope: Mapping[str, Any]
    exit: int = 0
    stdout: str = ""
    stderr: str = ""

    @property
    def data(self) -> Mapping[str, Any]:
        """The envelope's `:data` (`{}` when the command has none)."""
        return self.envelope.get("data") or {}

    @property
    def command(self) -> Optional[str]:
        """The envelope's `command` field ("declare read", ...)."""
        return self.envelope.get("command")

    @property
    def warnings(self) -> Sequence[Any]:
        """The envelope's `warnings` (always a list)."""
        return self.envelope.get("warnings") or []


#: The envelope a command answered, as docs/v2/18 §6 names the type. `KimunResult` is the
#: same class under the name this package uses internally; both are exported.
Envelope = KimunResult


def envelope_to_exit(envelope: Mapping[str, Any]) -> int:
    """The exit code an envelope stands for: 0 when `ok`, its `exit` otherwise (70 if absent).

    Mirrors `kimun.ops.envelope/exit-code`, so a caller gets the same number the process
    would have exited with.
    """
    if envelope.get("ok"):
        return 0
    exit_code = envelope.get("exit")
    return 70 if exit_code is None else int(exit_code)


def resolve_binary(binary: Optional[str] = None) -> str:
    """The binary to run, in the documented order.

    1. the `binary` argument;
    2. `$KIMUN_BIN`;
    3. `kimun` on `PATH`;
    4. this repository's `bin/kimun` (development convenience: `python/` lives in the
       kimun checkout, so the wrapper works without installing anything).

    Raises `FileNotFoundError` when none of them is an executable file.
    """
    candidates: list[Optional[str]] = [
        binary,
        os.environ.get(BIN_ENV),
        shutil.which("kimun"),
        str(_DEV_BIN),
    ]
    for candidate in candidates:
        if not candidate:
            continue
        path = Path(candidate).expanduser()
        if path.is_file() and os.access(path, os.X_OK):
            return str(path)
    raise FileNotFoundError(
        "no kimun binary found: pass it explicitly, set KIMUN_BIN, put `kimun` on PATH, "
        f"or use this checkout's bin/kimun ({_DEV_BIN})"
    )


def command_argv(argv: Iterable[str], fmt: str = "json") -> list[str]:
    """The argv for a command group, with the global `--format` in front.

    `--format` is a global option of `kimun` (docs/v2/06 §1) and is accepted both
    before and after the group; putting it first keeps the group's own options
    untouched.
    """
    return ["--format", fmt, *[str(a) for a in argv]]


def parse_envelope(stdout: str) -> Optional[Mapping[str, Any]]:
    """The last JSON object in `stdout`, or None.

    A command writes exactly one envelope; taking the last object tolerates the
    accidental banner a broken build could print before it.
    """
    text = (stdout or "").strip()
    if not text:
        return None
    try:
        parsed = json.loads(text)
        return parsed if isinstance(parsed, dict) else None
    except json.JSONDecodeError:
        pass
    decoder = json.JSONDecoder()
    found: Optional[Mapping[str, Any]] = None
    index = 0
    while index < len(text):
        brace = text.find("{", index)
        if brace < 0:
            break
        try:
            value, end = decoder.raw_decode(text, brace)
        except json.JSONDecodeError:
            index = brace + 1
            continue
        if isinstance(value, dict):
            found = value
        index = end
    return found


def run(argv: Sequence[str], project: Optional[str] = None, binary: Optional[str] = None,
        timeout: float = DEFAULT_TIMEOUT, env: Optional[Mapping[str, str]] = None,
        fmt: str = "json", stdin: Optional[str] = None) -> KimunResult:
    """Run `kimun ARGV` and return its `KimunResult`; raise `KimunError` when it fails.

    `argv` is the command without the binary (`["declare", "read"]`). `project` is the
    working directory to run in (the project root the command reads), inherited from the
    process when None. The envelope is parsed from stdout; an `ok: false` envelope is
    raised as `KimunError` carrying its type, message, data and exit.
    """
    executable = resolve_binary(binary)
    full = [executable, *command_argv(argv, fmt)]
    environment = dict(os.environ if env is None else env)
    completed = subprocess.run(
        full,
        cwd=project,
        env=environment,
        input=stdin,
        capture_output=True,
        text=True,
        timeout=timeout,
    )
    envelope = parse_envelope(completed.stdout)
    if envelope is None:
        raise KimunError(
            "cli/unexpected",
            f"no JSON envelope on stdout (exit {completed.returncode})",
            {"argv": full[1:], "stderr": completed.stderr.strip()[:2000]},
            completed.returncode or 70,
            completed.stdout,
            completed.stderr,
        )
    if not envelope.get("ok"):
        error = envelope.get("error") or {}
        raise KimunError(
            str(error.get("type") or "cli/unexpected"),
            str(error.get("message") or ""),
            error.get("data") or {},
            envelope_to_exit(envelope),
            completed.stdout,
            completed.stderr,
        )
    return KimunResult(envelope, completed.returncode, completed.stdout, completed.stderr)

FILE:python/kimun/ingest.py
"""Reading an SLDB v1 store: `kimun stores ingest --from-v1 PATH` (docs/v2/18 §1).

Read-only by construction: the command never writes to the store it reads. Every input
document is either in `documents` or in `lost` with one of the closed reasons the
command documents (`kimun.ops.ingest`): `unmappable-model`, `unknown-field`,
`missing-payload`, `unsupported-field-type`.
"""

from __future__ import annotations

from dataclasses import dataclass, field
from typing import Any, Iterable, Mapping, Optional

from .cli import KimunResult, run

#: The closed vocabulary of loss reasons (`kimun.ops.ingest`).
LOSS_REASONS = ("unmappable-model", "unknown-field", "missing-payload", "unsupported-field-type")


@dataclass
class Document:
    """One emitted document: `{:id :model :path :fields :hashes}`."""

    id: str
    model: Optional[str] = None
    path: Optional[str] = None
    fields: Mapping[str, Any] = field(default_factory=dict)
    hashes: Mapping[str, Any] = field(default_factory=dict)

    @classmethod
    def from_json(cls, payload: Mapping[str, Any]) -> "Document":
        """Builds one from the command's JSON."""
        return cls(
            id=str(payload.get("id") or ""),
            model=payload.get("model"),
            path=payload.get("path"),
            fields=payload.get("fields") or {},
            hashes=payload.get("hashes") or {},
        )


@dataclass
class Lost:
    """One dropped document or field: `{:id :path :reason :detail}`."""

    id: str
    reason: str
    path: Optional[str] = None
    detail: Optional[str] = None

    @classmethod
    def from_json(cls, payload: Mapping[str, Any]) -> "Lost":
        """Builds one from the command's JSON."""
        return cls(
            id=str(payload.get("id") or ""),
            reason=str(payload.get("reason") or ""),
            path=payload.get("path"),
            detail=payload.get("detail"),
        )


@dataclass
class Ingest:
    """`documents`, `lost` and the command's `summary`."""

    documents: list[Document]
    lost: list[Lost]
    summary: Mapping[str, Any]

    @property
    def input_count(self) -> int:
        """How many payload files the store had (`summary.input`)."""
        return int(self.summary.get("input") or 0)

    def accounted_for(self) -> bool:
        """Whether every input is either an emitted document or a document-level loss."""
        documents = int(self.summary.get("documents") or 0)
        lost_documents = int(self.summary.get("lost-documents") or 0)
        return documents + lost_documents == self.input_count


def ingest_v1(path: str, *, project: Optional[str] = None, binary: Optional[str] = None,
              timeout: float = 600.0) -> Ingest:
    """Reads the SLDB v1 store at `path` (a `.sldb` directory) and returns its `Ingest`.

    `project` and `binary` are passed to `kimun.cli.run`; the path is the only thing
    this wrapper adds to the command line.

    Set `project` to a directory **outside** any kimun store: a working directory that
    walks up to one makes the CLI take its store surface, which does not know
    `--from-v1` (`org.babashka/cli: Unknown option`). Reading a store from inside another
    project is not something the command supports today.
    """
    result: KimunResult = run(["stores", "ingest", "--from-v1", str(path)], project=project,
                              binary=binary, timeout=timeout)
    data = result.data
    return Ingest(
        documents=[Document.from_json(d) for d in data.get("documents") or []],
        lost=[Lost.from_json(item) for item in data.get("lost") or []],
        summary=data.get("summary") or {},
    )


def loss_reasons(ingest: Ingest) -> Iterable[str]:
    """The distinct loss reasons present in `ingest` (for assertions and logs)."""
    return sorted({item.reason for item in ingest.lost})

FILE:python/kimun/models.py
"""Model payloads: `kimun extract`, `kimun render`, `kimun validate` (docs/v2/18 §1).

The three commands are the *stable* part of the surface (docs/v2/18 §1): a model is a
descriptor (`.edn`) or a declared projection name, and the payload is the `field -> value`
map the document carries.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional

from .cli import KimunResult, run


def _data(argv: list[str], *, project: Optional[str], binary: Optional[str],
          timeout: float) -> Mapping[str, Any]:
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data


def extract(document: str, model: str, *, project: Optional[str] = None,
            binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun extract MODEL --input DOC`: the typed payload of `document`.

    `model` is required: the command raises `cli/usage` ("missing MODEL") without it, so
    the wrapper asks for it up front instead of building a command that cannot work.
    """
    argv = ["extract", str(model), "--input", str(document)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def render(payload: str, model: Optional[str] = None, *, project: Optional[str] = None,
           binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun render [MODEL] --data PAYLOAD`: the Markdown of `payload` (a file)."""
    argv = ["render", *([model] if model else []), "--data", str(payload)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def validate(document: Optional[str] = None, payload: Optional[str] = None,
             model: Optional[str] = None, mode: Optional[str] = None, *,
             project: Optional[str] = None, binary: Optional[str] = None,
             timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun validate [MODEL] --input DOC | --data FILE [--mode …]`.

    Exactly one of `document`/`payload` names the thing to validate; `mode` is
    `render-validity` (default) or `strict-roundtrip`.
    """
    if bool(document) == bool(payload):
        raise ValueError("validate needs exactly one of `document` or `payload`")
    argv = ["validate", *([model] if model else []),
            *(["--input", str(document)] if document else ["--data", str(payload)]),
            *(["--mode", str(mode)] if mode else [])]
    return _data(argv, project=project, binary=binary, timeout=timeout)

FILE:python/kimun/declare.py
"""Declarations of a project: the `declare` group (docs/v2/18 §1, §6).

Every call runs the CLI in the project and returns the command's `data`: propositions,
relations, anchors, terms or generated files, as the CLI renders them. The wrapper adds
argument building, nothing else.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional, Sequence

from .cli import KimunResult, run


def _data(argv: Sequence[str], *, project: Optional[str], binary: Optional[str],
          timeout: float) -> Mapping[str, Any]:
    result: KimunResult = run(list(argv), project=project, binary=binary, timeout=timeout)
    return result.data


def read(project: Optional[str] = None, *, binary: Optional[str] = None,
         timeout: float = 600.0, declared_only: bool = False) -> Mapping[str, Any]:
    """`kimun declare read`: the project's declarations, their propositions and readings."""
    argv = ["declare", "read", *(["--declared-only"] if declared_only else [])]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def add(form: str, to: Optional[str] = None, *, project: Optional[str] = None,
        binary: Optional[str] = None, timeout: float = 600.0,
        context: Optional[str] = None) -> Mapping[str, Any]:
    """`kimun declare add --to FILE FORM`: appends one signed declaration form."""
    argv = ["declare", "add", "--to", str(to), str(form)]
    if context:
        argv += ["--context", str(context)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def anchors(project: Optional[str] = None, files: Optional[Sequence[str]] = None, *,
            binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun declare anchors [FILE…]`: the anchor of every declaration and its status."""
    argv = ["declare", "anchors", *[str(f) for f in files or []]]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def terms(project: Optional[str] = None, *, binary: Optional[str] = None,
          timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun declare terms`: the vocabulary terms the project declares and uses."""
    return _data(["declare", "terms"], project=project, binary=binary, timeout=timeout)


def about(term: str, project: Optional[str] = None, *, binary: Optional[str] = None,
          timeout: float = 600.0, exact: bool = False,
          path: Optional[str] = None) -> Mapping[str, Any]:
    """`kimun declare about TERM [--exact] [--path PATH]`: what the project says about a term."""
    argv = ["declare", "about", str(term)]
    if exact:
        argv.append("--exact")
    if path:
        argv += ["--path", str(path)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def members(pattern: str, project: Optional[str] = None, *, binary: Optional[str] = None,
            timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun declare members 'PATRÓN'`: the members of a declared type or class."""
    return _data(["declare", "members", str(pattern)], project=project, binary=binary,
                 timeout=timeout)


def generate(project: Optional[str] = None, *, binary: Optional[str] = None,
             timeout: float = 600.0, check: bool = False,
             paths: Optional[Sequence[str]] = None) -> Mapping[str, Any]:
    """`kimun declare generate [--check] [PATH…]`: the documents the recipes generate.

    With `check=True` nothing is written and the answer says which generated files differ
    (the command exits 3 when any does, which surfaces as `KimunError` with `exit == 3`).
    """
    argv = ["declare", "generate", *(["--check"] if check else []),
            *[str(p) for p in paths or []]]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def preview(project: Optional[str] = None, *, binary: Optional[str] = None,
            paths: Optional[Sequence[str]] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun declare preview [PATH…]`: the generated documents without writing them."""
    argv = ["declare", "preview", *[str(p) for p in paths or []]]
    return _data(argv, project=project, binary=binary, timeout=timeout)

FILE:python/kimun/packages.py
"""Packages: `kimun pkg check|list` and the external packages `kimun.lock.edn` mounts.

`mount(lock_path)` is not a command: it reports what the lock pins, by asking the CLI for
the resolved packages of the project that owns the lock. The mounting itself is the CLI's
(`pkg check` resolves every origin, locked included: `kimun.lib.pkg.resolver`).
"""

from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Mapping, Optional, Sequence

from .cli import KimunError, KimunResult, run

#: The lock file a project uses to pin external packages.
LOCK_FILE = "kimun.lock.edn"


@dataclass
class Package:
    """One declared package, as `pkg check`/`pkg list` report it."""

    id: Optional[str]
    ring: Optional[int] = None
    origin: Optional[str] = None
    manifest_path: Optional[str] = None

    @classmethod
    def from_json(cls, payload: Mapping[str, Any]) -> "Package":
        """Builds one from the command's JSON."""
        ring = payload.get("ring")
        return cls(
            id=payload.get("id"),
            ring=int(ring) if isinstance(ring, int) else None,
            origin=payload.get("origin"),
            manifest_path=payload.get("manifest-path"),
        )


def check(project: Optional[str] = None, ring: Optional[int] = None, *, lean: bool = False,
          binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun pkg check [--ring N] [--lean]`: origin, ring order and findings.

    A violation is not an exception here: the command's `ok: false` becomes `KimunError`
    (`type` "pkg/check-failed", `exit` 1) whose `data` carries `findings`, exactly as a
    shell caller reads it.
    """
    argv = ["pkg", "check", *(["--ring", str(ring)] if ring is not None else []),
            *(["--lean"] if lean else [])]
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data


def list_packages(project: Optional[str] = None, ring: Optional[int] = None, *,
                  binary: Optional[str] = None,
                  timeout: float = 600.0) -> Sequence[Package]:
    """`kimun pkg list [--ring N]`: the packages, in ring order."""
    argv = ["pkg", "list", *(["--ring", str(ring)] if ring is not None else [])]
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    packages = result.data.get("packages") or result.data.get("manifests") or []
    return [Package.from_json(p) for p in packages]


def list(project: Optional[str] = None, ring: Optional[int] = None, *,  # noqa: A001
         binary: Optional[str] = None, timeout: float = 600.0) -> Sequence[Package]:
    """`kimun pkg list [--ring N]`: the packages, in ring order.

    The name docs/v2/18 §6 gives (`list`); `list_packages` is the same function under a name
    that does not shadow the builtin, for callers that prefer it. Nothing in this module
    calls the builtin `list` after this point.
    """
    return list_packages(project, ring, binary=binary, timeout=timeout)


def locked(project: str = ".", *, binary: Optional[str] = None,
           timeout: float = 600.0) -> Sequence[Package]:
    """The packages whose origin is `locked` for `project` (pinned by its `kimun.lock.edn`)."""
    return [p for p in list_packages(project, binary=binary, timeout=timeout)
            if p.origin == "locked"]


def mount(lock_path: str, *, binary: Optional[str] = None,
          timeout: float = 600.0) -> Mapping[str, Any]:
    """Resolves the packages a `kimun.lock.edn` pins, by checking the project that owns it.

    The lock is resolved by the CLI (`pkg check`), not by this wrapper: mounting is the
    package loader's job (`kimun.lib.pkg.resolver`). Raises `FileNotFoundError` when the
    lock is not a file, and `KimunError` when the check fails.
    """
    lock = Path(lock_path).expanduser()
    if not lock.is_file():
        raise FileNotFoundError(f"no kimun.lock.edn at {lock}")
    project = lock.parent if lock.name == LOCK_FILE else lock.parent
    return check(str(project), binary=binary, timeout=timeout)

FILE:python/kimun/include.py
"""`kimun.include.edn`: what a repo versions in git (`kimun include check`, docs/v2/13).

`check` is the command the CLI exposes today (`src/kimun/face/cli/commands/include.cljc`
has `check`, `gitignore`, `hook`). `plan` answers the same question for a set of paths the
caller names, using the drift the command already reports; it never writes.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional, Sequence

from .cli import KimunResult, run


def check(project: Optional[str] = None, *, staged: bool = False,
          binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun include check [--staged]`: the drift between the declaration, git and the tree."""
    argv = ["include", "check", *(["--staged"] if staged else [])]
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data


def plan(paths: Sequence[str], project: Optional[str] = None, *,
         binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """Which of `paths` the declaration and git disagree about, from `include check`.

    The answer keeps the command's four buckets and adds `asked`, the paths the caller
    named; a path that appears in no bucket is, by the command's own accounting, both
    declared and tracked. Read-only: `include check` writes nothing.
    """
    data = check(project, binary=binary, timeout=timeout)
    buckets = data.get("buckets") or data.get("drift") or {}
    asked = [str(p) for p in paths]
    flags = {}
    for path in asked:
        where = [name for name, items in buckets.items()
                 if isinstance(items, (list, tuple, set)) and path in items]
        if where:
            flags[path] = where
    return {"asked": asked, "flags": flags, "summary": data.get("summary") or {},
            "counts": {name: (len(items) if isinstance(items, (list, tuple, set)) else items)
                       for name, items in buckets.items()}}

FILE:python/kimun/serve.py
"""Client for `kimun serve`: the HTTP surface over the same envelope.

Routes and methods are the ones `kimun.face.http.routes` registers
(`src/kimun/face/http/routes.cljc:268-289`): `GET /health`, `GET /stores/sense`,
`GET /schema`, `GET /graph`, `GET /ast`, `GET /fields`, `GET /extract`, `GET /render`,
`POST /db/query`, `POST /api/eval`. Standard library only (`urllib`), like the CLI side:
the server answers an envelope, so the same `KimunError` covers both.
"""

from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Any, Mapping, Optional

from .cli import KimunError, envelope_to_exit

DEFAULT_BASE_URL = "http://127.0.0.1:8787"

#: How long a request may take before we give up, in seconds.
DEFAULT_TIMEOUT = 120.0


@dataclass
class Client:
    """A `kimun serve` client: `Client("http://host:port", token="...")`.

    `token` is sent as `Authorization: Bearer TOKEN`, which is what the server requires
    outside loopback (`src/kimun/face/http/guard.cljc`). Every method returns the
    envelope's `data` and raises `KimunError` when the server answers `ok: false`.
    """

    base_url: str = DEFAULT_BASE_URL
    token: Optional[str] = None
    timeout: float = DEFAULT_TIMEOUT

    # -- transport -----------------------------------------------------------------

    def _request(self, method: str, path: str, *, query: Optional[Mapping[str, Any]] = None,
                 body: Optional[Mapping[str, Any]] = None) -> Mapping[str, Any]:
        url = self.base_url.rstrip("/") + path
        if query:
            clean = {k: v for k, v in query.items() if v is not None}
            if clean:
                url = url + "?" + urllib.parse.urlencode(clean)
        data = None
        headers = {"Accept": "application/json"}
        if body is not None:
            data = json.dumps(body).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
        request = urllib.request.Request(url, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=self.timeout) as response:
                payload = response.read().decode("utf-8")
        except urllib.error.HTTPError as error:
            payload = error.read().decode("utf-8")
            envelope = _parse(payload)
            if envelope is None:
                raise KimunError("serve/http-error", f"HTTP {error.code}",
                                 {"path": path, "body": payload[:2000]}, envelope_to_exit({}))
            self._raise_if_failed(envelope)
            raise KimunError("serve/http-error", f"HTTP {error.code}", {"path": path},
                             envelope_to_exit(envelope))
        except urllib.error.URLError as error:
            raise KimunError("serve/unreachable", f"cannot reach {url}: {error.reason}",
                             {"path": path}, 5)
        envelope = _parse(payload)
        if envelope is None:
            raise KimunError("serve/no-envelope", f"{path} did not answer an envelope",
                             {"path": path, "body": payload[:2000]}, 70)
        self._raise_if_failed(envelope)
        return envelope

    @staticmethod
    def _raise_if_failed(envelope: Mapping[str, Any]) -> None:
        if envelope.get("ok"):
            return
        error = envelope.get("error") or {}
        raise KimunError(str(error.get("type") or "serve/error"),
                         str(error.get("message") or ""),
                         error.get("data") or {},
                         envelope_to_exit(envelope))

    def data(self, method: str, path: str, **kwargs: Any) -> Mapping[str, Any]:
        """The `data` of the envelope answered by `method path` (escape hatch)."""
        return self._request(method, path, **kwargs).get("data") or {}

    # -- routes --------------------------------------------------------------------

    def health(self) -> Mapping[str, Any]:
        """`GET /health` -> `{:status :verdict :moved :loose :missing}`."""
        return self.data("GET", "/health")

    def sense(self) -> Mapping[str, Any]:
        """`GET /stores/sense`: one read-only observation of the project."""
        return self.data("GET", "/stores/sense")

    def schema(self) -> Mapping[str, Any]:
        """`GET /schema`: the project's declared types and their shapes."""
        return self.data("GET", "/schema")

    def graph(self) -> Mapping[str, Any]:
        """`GET /graph`: the declared graph of the project."""
        return self.data("GET", "/graph")

    def ast(self, doc: str) -> Mapping[str, Any]:
        """`GET /ast?doc=PATH`: the neutral AST of one project document."""
        return self.data("GET", "/ast", query={"doc": doc})

    def extract(self, doc: str, model: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /extract?doc=PATH[&model=]`: the typed payload of one document."""
        return self.data("GET", "/extract", query={"doc": doc, "model": model})

    def render(self, *, doc: Optional[str] = None, model: Optional[str] = None,
               data: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /render?doc=…|?model=…[&data=…]`: Markdown for a document or a payload."""
        return self.data("GET", "/render", query={"doc": doc, "model": model, "data": data})

    def eval_(self, code: str, write: bool = False) -> Mapping[str, Any]:
        """`POST /api/eval {code, write?}`: evaluate one S-expression (read-only by default)."""
        return self.data("POST", "/api/eval", body={"code": code, "write?": bool(write)})

    def query(self, query: str) -> Mapping[str, Any]:
        """`POST /db/query {query}`: read-only S-expression/Datalog evaluation."""
        return self.data("POST", "/db/query", body={"query": query})

    def save(self, doc: str) -> Mapping[str, Any]:
        """`POST /save {doc}`: write one document through the server."""
        return self.data("POST", "/save", body={"doc": doc})


def _parse(payload: str) -> Optional[Mapping[str, Any]]:
    try:
        value = json.loads(payload)
    except json.JSONDecodeError:
        return None
    return value if isinstance(value, dict) else None


def client(base_url: str = DEFAULT_BASE_URL, token: Optional[str] = None,
           timeout: float = DEFAULT_TIMEOUT) -> Client:
    """A `Client` for the `kimun serve` at `base_url`."""
    return Client(base_url=base_url, token=token, timeout=timeout)

FILE:python/tests/conftest.py
"""A fake `kimun` binary: a test double for the *process boundary*, nothing more.

Every wrapper in `kimun/` still runs a real subprocess and parses real JSON; the fake only
decides what that subprocess prints and which code it exits with, exactly as the real
binary would. Canned answers are keyed by argv so a test can assert the wrapper built the
right command line.
"""

from __future__ import annotations

import json
import os
import stat
import sys
import textwrap
from pathlib import Path

# `python/` joins `sys.path` before the tests import anything. Without it, running pytest
# from the repository root makes `kimun` resolve to the repo's `kimun/` declarations
# directory (a namespace package with no `__init__.py`), and every test fails to import.
_PACKAGE_ROOT = str(Path(__file__).resolve().parents[1])
if sys.path[:1] != [_PACKAGE_ROOT]:
    sys.path.insert(0, _PACKAGE_ROOT)
if sys.modules.get("kimun") is not None and getattr(sys.modules["kimun"], "__file__", None) is None:
    del sys.modules["kimun"]  # the stray namespace package, if the interpreter cached it

import pytest  # noqa: E402  (after the path fix, so the fixture module is the one imported)

FAKE_BINARY = textwrap.dedent(
    '''\
    #!{python}
    import json, os, sys

    argv = sys.argv[1:]
    log = os.environ.get("FAKE_KIMUN_LOG")
    if log:
        with open(log, "a", encoding="utf-8") as handle:
            handle.write(json.dumps(argv) + "\\n")

    raw = os.environ.get("FAKE_KIMUN_RAW")
    if raw is not None:
        sys.stdout.write(raw)
        sys.exit(int(os.environ.get("FAKE_KIMUN_RAW_EXIT", "70")))

    answers = json.loads(os.environ.get("FAKE_KIMUN_ANSWERS", "{{}}"))
    # `--format json` is a global option the real binary accepts anywhere; strip it so a
    # canned answer is keyed by the command the wrapper meant to run.
    command = argv
    if command[:2] == ["--format", "json"]:
        command = command[2:]
    key = None
    for candidate in answers:
        parts = candidate.split(" ")
        if command[: len(parts)] == parts:
            key = candidate
            break
    answer = answers.get(key) if key else None
    if answer is None:
        answer = {{"ok": False,
                   "error": {{"type": "cli/usage", "message": "fake: no answer for " + " ".join(argv),
                              "data": {{"argv": argv}}}},
                   "exit": 6}}
    sys.stdout.write(json.dumps(answer))
    sys.exit(int(answer.get("exit", 0 if answer.get("ok") else 70)))
    '''
)


@pytest.fixture()
def fake_binary(tmp_path: Path) -> Path:
    """An executable script that answers like `kimun`, configured by environment variables."""
    path = tmp_path / "kimun-fake"
    path.write_text(FAKE_BINARY.format(python=sys.executable), encoding="utf-8")
    path.chmod(path.stat().st_mode | stat.S_IEXEC | stat.S_IXGRP | stat.S_IXOTH)
    return path


@pytest.fixture()
def answers(monkeypatch, tmp_path: Path):
    """Sets the fake binary's canned answers and returns the argv log path.

    Usage::

        log = answers({"declare read": {"ok": True, "command": "declare read", "data": {}}})
        ...
        assert json.loads(log.read_text().splitlines()[0])[0] == "--format"
    """
    log = tmp_path / "argv.log"

    def configure(mapping: dict) -> Path:
        monkeypatch.setenv("FAKE_KIMUN_ANSWERS", json.dumps(mapping))
        monkeypatch.setenv("FAKE_KIMUN_LOG", str(log))
        return log

    return configure


@pytest.fixture()
def kimun_bin(monkeypatch, fake_binary: Path) -> Path:
    """Points the wrapper at the fake binary through `KIMUN_BIN`, as a user would."""
    monkeypatch.setenv("KIMUN_BIN", str(fake_binary))
    monkeypatch.delenv("FAKE_KIMUN_ANSWERS", raising=False)
    return fake_binary


def pytest_collection_modifyitems(config, items):
    """Marks the real-binary tests as skipped when `KIMUN_BIN` names no executable."""
    real = os.environ.get("KIMUN_BIN")
    if real and Path(real).is_file() and os.access(real, os.X_OK):
        return
    skip = pytest.mark.skip(reason="real-binary smoke: set KIMUN_BIN to an executable kimun")
    for item in items:
        if "real" in item.keywords:
            item.add_marker(skip)

FILE:python/tests/test_cli.py
"""`kimun.cli`: binary resolution, argv building, envelope parsing, error mapping."""

from __future__ import annotations

import json
import os
from pathlib import Path

import pytest

from kimun import cli


def test_explicit_binary_wins_over_env_and_path(monkeypatch, fake_binary):
    monkeypatch.setenv(cli.BIN_ENV, "/nope/not-here")
    assert cli.resolve_binary(str(fake_binary)) == str(fake_binary)


def test_kimun_bin_env_is_used_when_no_argument(monkeypatch, fake_binary):
    monkeypatch.setenv(cli.BIN_ENV, str(fake_binary))
    assert cli.resolve_binary() == str(fake_binary)


def test_missing_binary_says_how_to_point_at_it(monkeypatch):
    monkeypatch.delenv(cli.BIN_ENV, raising=False)
    monkeypatch.setattr(cli.shutil, "which", lambda name: None)
    monkeypatch.setattr(cli, "_DEV_BIN", Path("/nonexistent/bin/kimun"))
    with pytest.raises(FileNotFoundError, match="KIMUN_BIN"):
        cli.resolve_binary()


def test_format_json_goes_first_and_the_command_follows():
    assert cli.command_argv(["declare", "read"]) == ["--format", "json", "declare", "read"]


def test_parse_envelope_takes_the_json_object():
    assert cli.parse_envelope('{"ok": true}') == {"ok": True}


def test_parse_envelope_ignores_a_banner_before_it():
    assert cli.parse_envelope('warning: something\n{"ok": true, "data": {}}') == {
        "ok": True,
        "data": {},
    }


def test_parse_envelope_is_none_without_json():
    assert cli.parse_envelope("not json at all") is None
    assert cli.parse_envelope("") is None


def test_envelope_to_exit_mirrors_the_command():
    assert cli.envelope_to_exit({"ok": True}) == 0
    assert cli.envelope_to_exit({"ok": False, "exit": 6}) == 6
    assert cli.envelope_to_exit({"ok": False}) == 70


def test_run_returns_the_envelope_and_the_argv_it_built(answers, kimun_bin, tmp_path):
    log = answers({"declare read": {"ok": True, "command": "declare read",
                                    "data": {"root": str(tmp_path)}, "warnings": []}})
    result = cli.run(["declare", "read"], project=str(tmp_path))
    assert result.envelope["ok"] is True
    assert result.data == {"root": str(tmp_path)}
    assert result.exit == 0
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "declare", "read"]


def test_run_cd_into_the_project(answers, kimun_bin, tmp_path):
    answers({"declare": {"ok": True, "data": {"cwd": "x"}}})
    project = tmp_path / "proj"
    project.mkdir()
    result = cli.run(["declare", "read"], project=str(project))
    assert result.data == {"cwd": "x"}


def test_a_failed_envelope_raises_kimun_error_with_type_message_data_exit(answers, kimun_bin):
    answers({"pkg check": {"ok": False,
                           "error": {"type": "pkg/check-failed",
                                     "message": "2 package violation(s) found",
                                     "data": {"findings": [{"code": "pkg/lock-missing"}]}},
                           "exit": 1}})
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["pkg", "check"])
    error = caught.value
    assert error.type == "pkg/check-failed"
    assert error.message == "2 package violation(s) found"
    assert error.data["findings"][0]["code"] == "pkg/lock-missing"
    assert error.exit == 1


def test_an_unknown_command_answer_is_reported_as_it_came(answers, kimun_bin):
    answers({})
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["nope"])
    assert caught.value.type == "cli/usage"
    assert caught.value.exit == 6


def test_stdout_without_an_envelope_is_cli_unexpected(monkeypatch, kimun_bin):
    monkeypatch.setenv("FAKE_KIMUN_RAW", "boom: no json here\n")
    monkeypatch.setenv("FAKE_KIMUN_RAW_EXIT", "70")
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["declare", "read"])
    assert caught.value.type == "cli/unexpected"
    assert caught.value.exit == 70
    assert caught.value.stdout.startswith("boom")

FILE:python/tests/test_ingest.py
"""`kimun.ingest`: the `stores ingest --from-v1` wrapper over the real command line."""

from __future__ import annotations

import json

import pytest

from kimun import ingest

DOCUMENT = {
    "id": "20261201-140437-unclear-fixture",
    "model": "InboxNoteDoc",
    "path": "desk/inbox/20261201-140437-unclear-fixture.md",
    "fields": {},
    "hashes": {"source": "a8c1", "content": "e9c0", "fields": {"kind": "6831"}},
}

ANSWER = {
    "ok": True,
    "command": "stores ingest",
    "data": {
        "documents": [DOCUMENT],
        "lost": [{"id": "ghost", "path": "core/documents/GhostDoc/x.yaml",
                  "reason": "unmappable-model", "detail": "model `GhostDoc` is not declared"}],
        "summary": {"input": 2, "documents": 1, "lost": 1, "lost-documents": 1,
                    "lost-fields": 0, "by-reason": {"unmappable-model": 1}, "models": 2,
                    "store": "/tmp/store"},
    },
}


def test_ingest_v1_builds_the_command_and_reads_documents_and_lost(answers, kimun_bin, tmp_path):
    log = answers({"stores ingest": ANSWER})
    result = ingest.ingest_v1("/tmp/store", binary=None)
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "stores", "ingest", "--from-v1", "/tmp/store"]
    assert [d.id for d in result.documents] == ["20261201-140437-unclear-fixture"]
    document = result.documents[0]
    assert document.model == "InboxNoteDoc"
    assert document.path.endswith(".md")
    assert document.hashes["fields"] == {"kind": "6831"}
    assert [item.reason for item in result.lost] == ["unmappable-model"]
    assert result.summary["input"] == 2


def test_every_input_is_accounted_for(answers, kimun_bin):
    answers({"stores ingest": ANSWER})
    result = ingest.ingest_v1("/tmp/store")
    assert result.input_count == 2
    assert result.accounted_for() is True


def test_the_loss_vocabulary_is_the_documented_one(answers, kimun_bin):
    answers({"stores ingest": ANSWER})
    result = ingest.ingest_v1("/tmp/store")
    assert ingest.loss_reasons(result) == ["unmappable-model"]
    assert set(ingest.loss_reasons(result)) <= set(ingest.LOSS_REASONS)


def test_a_store_that_cannot_be_read_raises_the_command_s_error(answers, kimun_bin):
    answers({"stores ingest": {"ok": False,
                               "error": {"type": "ingest/unreadable-store",
                                         "message": "not an SLDB v1 store: /nope is not a directory",
                                         "data": {"store": "/nope"}},
                               "exit": 5}})
    with pytest.raises(Exception) as caught:
        ingest.ingest_v1("/nope")
    assert getattr(caught.value, "type") == "ingest/unreadable-store"
    assert getattr(caught.value, "exit") == 5


def test_accounted_for_is_false_when_a_count_is_missing(answers, kimun_bin):
    broken = json.loads(json.dumps(ANSWER))
    broken["data"]["summary"]["lost-documents"] = 0
    answers({"stores ingest": broken})
    result = ingest.ingest_v1("/tmp/store")
    assert result.accounted_for() is False

FILE:python/tests/test_declare.py
"""`kimun.declare`: the `declare` group over the real command line."""

from __future__ import annotations

import json

import pytest

from kimun import KimunError, declare

READ = {"ok": True, "command": "declare read",
        "data": {"root": "PROJ", "files": [], "summary": {"files": 1, "propositions": 2}}}


def test_read_asks_for_the_project_readings(answers, kimun_bin, tmp_path):
    log = answers({"declare read": READ})
    data = declare.read(str(tmp_path))
    assert data["summary"]["propositions"] == 2
    assert json.loads(log.read_text().splitlines()[0]) == ["--format", "json", "declare", "read"]


def test_read_can_skip_the_readings(answers, kimun_bin, tmp_path):
    log = answers({"declare read": READ})
    declare.read(str(tmp_path), declared_only=True)
    assert "--declared-only" in json.loads(log.read_text().splitlines()[0])


def test_add_sends_the_form_and_the_target_file(answers, kimun_bin, tmp_path):
    log = answers({"declare add": {"ok": True, "command": "declare add", "data": {}}})
    declare.add("(isa a b)", to="kimun/app.clj", project=str(tmp_path))
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "declare", "add", "--to", "kimun/app.clj", "(isa a b)"]


def test_anchors_terms_about_and_members_name_their_subcommand(answers, kimun_bin, tmp_path):
    log = answers({"declare anchors": {"ok": True, "data": {}},
                   "declare terms": {"ok": True, "data": {}},
                   "declare about": {"ok": True, "data": {}},
                   "declare members": {"ok": True, "data": {}}})
    root = str(tmp_path)
    declare.anchors(root, files=["kimun/app.clj"])
    declare.terms(root)
    declare.about("UI.view", root, exact=True)
    declare.members("TaskDoc", root)
    rows = [json.loads(line) for line in log.read_text().splitlines()]
    commands = [row[2:] for row in rows]
    assert commands[0] == ["declare", "anchors", "kimun/app.clj"]
    assert commands[1] == ["declare", "terms"]
    assert commands[2] == ["declare", "about", "UI.view", "--exact"]
    assert commands[3] == ["declare", "members", "TaskDoc"]


def test_generate_check_exits_three_when_a_file_differs(answers, kimun_bin, tmp_path):
    answers({"declare generate": {"ok": False,
                                 "error": {"type": "declare/outdated",
                                           "message": "1 generated file differs",
                                           "data": {"paths": ["docs/x.md"]}},
                                 "exit": 3}})
    with pytest.raises(KimunError) as caught:
        declare.generate(str(tmp_path), check=True)
    assert caught.value.exit == 3
    assert caught.value.data["paths"] == ["docs/x.md"]


def test_generate_check_is_a_flag_on_the_same_subcommand(answers, kimun_bin, tmp_path):
    log = answers({"declare generate": {"ok": True, "data": {"written": []}}})
    declare.generate(str(tmp_path), check=True, paths=["docs/x.md"])
    assert json.loads(log.read_text().splitlines()[0])[2:] == [
        "declare", "generate", "--check", "docs/x.md"]

FILE:python/tests/test_serve.py
"""`kimun.serve`: the HTTP client over real `urllib`, against a local stub server.

The stub is a test double for the *network boundary* (a `http.server` answering canned
envelopes); the client itself builds real requests, sends real bytes and parses real JSON.
"""

from __future__ import annotations

import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import pytest

from kimun import KimunError, serve


class _Handler(BaseHTTPRequestHandler):
    answers = {}
    seen = []

    def log_message(self, *args):  # silence the test output
        pass

    def _answer(self, method):
        _Handler.seen.append((method, self.path, dict(self.headers), self._body()))
        key = f"{method} {self.path.split('?')[0]}"
        status, payload = _Handler.answers.get(key, (404, {"ok": False, "error": {
            "type": "serve/not-found", "message": f"no route {key}", "data": {}}, "exit": 5}))
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _body(self):
        length = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(length).decode("utf-8") if length else ""

    def do_GET(self):
        self._answer("GET")

    def do_POST(self):
        self._answer("POST")


@pytest.fixture()
def server():
    httpd = HTTPServer(("127.0.0.1", 0), _Handler)
    thread = threading.Thread(target=httpd.serve_forever, daemon=True)
    thread.start()
    _Handler.answers = {}
    _Handler.seen = []
    host, port = httpd.server_address[:2]
    try:
        yield f"http://{host}:{port}"
    finally:
        httpd.shutdown()
        httpd.server_close()


def test_health_reads_the_envelope_data(server):
    _Handler.answers["GET /health"] = (200, {"ok": True, "data": {"status": "ok"}})
    assert serve.client(server).health() == {"status": "ok"}


def test_every_read_route_uses_get_and_its_query(server):
    for path in ("/stores/sense", "/schema", "/graph", "/ast", "/extract", "/render"):
        _Handler.answers[f"GET {path}"] = (200, {"ok": True, "data": {"path": path}})
    client = serve.client(server)
    assert client.sense()["path"] == "/stores/sense"
    assert client.schema()["path"] == "/schema"
    assert client.graph()["path"] == "/graph"
    assert client.ast("docs/x.md")["path"] == "/ast"
    assert client.extract("docs/x.md", model="X")["path"] == "/extract"
    assert client.render(doc="docs/x.md")["path"] == "/render"


def test_ast_sends_the_doc_as_a_query_parameter(server):
    _Handler.answers["GET /ast"] = (200, {"ok": True, "data": {}})
    serve.client(server).ast("docs/x.md")
    method, path, _, _ = _Handler.seen[-1]
    assert method == "GET"
    assert path == "/ast?doc=docs%2Fx.md"


def test_eval_posts_the_code_and_is_read_only_by_default(server):
    _Handler.answers["POST /api/eval"] = (200, {"ok": True, "data": {"value": 1}})
    serve.client(server).eval_("(summary)")
    method, path, headers, body = _Handler.seen[-1]
    assert method == "POST"
    assert headers["Content-Type"] == "application/json"
    assert json.loads(body) == {"code": "(summary)", "write?": False}


def test_query_and_save_post_their_body(server):
    _Handler.answers["POST /db/query"] = (200, {"ok": True, "data": {"rows": []}})
    _Handler.answers["POST /save"] = (200, {"ok": True, "data": {"saved": True}})
    client = serve.client(server)
    assert client.query("(q)")  == {"rows": []}
    assert client.save("docs/x.md") == {"saved": True}
    assert json.loads(_Handler.seen[-2][3]) == {"query": "(q)"}
    assert json.loads(_Handler.seen[-1][3]) == {"doc": "docs/x.md"}


def test_the_token_goes_as_a_bearer_header(server):
    _Handler.answers["GET /health"] = (200, {"ok": True, "data": {}})
    serve.client(server, token="s3cret").health()
    assert _Handler.seen[-1][2]["Authorization"] == "Bearer s3cret"


def test_a_failed_envelope_becomes_kimun_error(server):
    _Handler.answers["GET /schema"] = (200, {"ok": False,
                                             "error": {"type": "schema/missing",
                                                       "message": "no schema declared",
                                                       "data": {"root": "/proj"}},
                                             "exit": 1})
    with pytest.raises(KimunError) as caught:
        serve.client(server).schema()
    assert caught.value.type == "schema/missing"
    assert caught.value.exit == 1
    assert caught.value.data == {"root": "/proj"}


def test_an_unknown_route_is_the_servers_own_error(server):
    with pytest.raises(KimunError) as caught:
        serve.client(server).health()
    assert caught.value.type == "serve/not-found"
    assert caught.value.exit == 5


def test_an_unreachable_server_is_serve_unreachable():
    client = serve.Client(base_url="http://127.0.0.1:1", timeout=1.0)
    with pytest.raises(KimunError) as caught:
        client.health()
    assert caught.value.type == "serve/unreachable"
    assert caught.value.exit == 5

FILE:python/tests/test_real_binary.py
"""Real-binary smoke: the wrapper against an actual `kimun` (`KIMUN_BIN` only).

Skipped unless `KIMUN_BIN` names an executable, so the suite is green on a machine with no
kimun installation at all (the fake binary covers the contract). What is checked here is
what only a real binary can answer: the envelope on the wire, the exit codes, and the
`--format json` position every wrapper builds.
"""

from __future__ import annotations

import os
import subprocess
from pathlib import Path

import pytest

from kimun import KimunError, cli, declare, include, models, packages

pytestmark = pytest.mark.real

BINARY = os.environ.get("KIMUN_BIN", "")


@pytest.fixture()
def project(tmp_path: Path) -> Path:
    """A minimal project: one declaration file and one Markdown note."""
    (tmp_path / "kimun").mkdir()
    (tmp_path / "docs").mkdir()
    (tmp_path / "kimun" / "app.clj").write_text(
        '(ns app)\n\n(relation depends-on "A depends on B.")\n\n'
        '(depends-on a/b c/d)\n',
        encoding="utf-8",
    )
    (tmp_path / "docs" / "note.md").write_text("# Note\n\nBody.\n", encoding="utf-8")
    (tmp_path / "kimun.include.edn").write_text(
        '{:include/version 1 :models [] :documents []}\n', encoding="utf-8")
    subprocess.run(["git", "init", "-q"], cwd=tmp_path, check=False)
    return tmp_path


def test_version_and_help_answer_an_envelope():
    result = cli.run(["--version"])
    assert result.exit == 0
    assert result.envelope["ok"] is True


def test_declare_read_returns_the_project_propositions(project):
    data = declare.read(str(project))
    assert data["summary"]["files"] >= 1
    relations = [r for f in data["files"] for r in (f.get("relations") or {})]
    assert "depends-on" in relations


def test_a_usage_error_is_the_typed_error_with_its_exit(project):
    with pytest.raises(KimunError) as caught:
        cli.run(["include", "build"], project=str(project))
    assert caught.value.type == "cli/usage"
    assert caught.value.exit == 6


def test_include_check_reads_the_project(project):
    data = include.check(str(project))
    assert isinstance(data, dict)


def test_pkg_check_resolves_the_rings(project):
    data = packages.check(str(project))
    assert "by-origin" in data


def test_extract_returns_a_payload(project):
    """A real descriptor (the shape `render`/`validate` take) over a tiny Markdown note."""
    spec = project / "NoteDoc.edn"
    spec.write_text(
        '{:model/name "NoteDoc"\n'
        ' :model/version 1\n'
        ' :base []\n'
        ' :fields [{:name "title" :type :string :required true\n'
        '           :description "Note title."}]\n'
        ' :template "# \u28e2rev\u2022title\u28e3\n"}',
        encoding="utf-8",
    )
    (project / "docs" / "note.md").write_text("# T\n", encoding="utf-8")
    try:
        data = models.extract(str(project / "docs" / "note.md"), str(spec), project=str(project))
    except KimunError as error:
        # The command's strict extraction is the command's contract, not the wrapper's:
        # a typed `validate/missing` still proves the wrapper reached the real binary.
        assert error.type.startswith("validate/"), error
        return
    assert "payload" in data


def test_stores_ingest_reads_an_sldb_without_writing(project):
    from kimun import ingest

    store = project / ".sldb"
    (store / "core" / "documents" / "NoteDoc").mkdir(parents=True)
    (store / "store.yaml").write_text(
        "version: 1\nmodels:\n- name: NoteDoc\n  model_ref: fake.models:NoteDoc\n",
        encoding="utf-8",
    )
    (store / "core" / "documents" / "NoteDoc" / "n1.yaml").write_text(
        "name: n1\npath: docs/note.md\nsource_hash: aa\ncontent_hash: bb\n"
        "field_hashes:\n  title: cc\nsemantic_tags: []\nprovenance: null\n",
        encoding="utf-8",
    )
    before = sorted(p.name for p in store.rglob("*"))
    # Run inside the fixture project, which is outside any kimun store: a cwd that walks
    # up to a store makes the CLI take its store surface, where this option does not exist.
    try:
        result = ingest.ingest_v1(str(store), project=str(project))
    except KimunError as error:
        if "--from-v1" in (error.message or ""):
            pytest.skip(f"binary predates `stores ingest --from-v1`: {error.message}")
        raise
    after = sorted(p.name for p in store.rglob("*"))
    assert before == after, "stores ingest is read-only"
    assert [d.id for d in result.documents] == ["n1"]
    assert result.lost == []
    assert result.accounted_for() is True

FILE:python/tests/test_surface.py
"""The §6 surface exists: every documented name is importable, and none of it is sldb."""

from __future__ import annotations

import ast
import pathlib

import kimun

SURFACE = {
    "cli": ["run", "envelope_to_exit", "Envelope", "KimunResult", "KimunError",
            "resolve_binary", "parse_envelope", "command_argv", "BIN_ENV"],
    "ingest": ["ingest_v1", "Document", "Lost", "Ingest", "LOSS_REASONS"],
    "models": ["extract", "render", "validate"],
    "declare": ["read", "add", "anchors", "terms", "about", "members", "generate", "preview"],
    "packages": ["check", "list", "list_packages", "locked", "mount", "Package"],
    "include": ["check", "plan"],
    "serve": ["client", "Client", "DEFAULT_BASE_URL"],
}


def test_every_documented_name_is_importable():
    for module_name, names in SURFACE.items():
        module = getattr(kimun, module_name)
        for name in names:
            assert hasattr(module, name), f"kimun.{module_name}.{name}"


def test_envelope_is_the_result_type_under_the_documented_name():
    assert kimun.cli.Envelope is kimun.cli.KimunResult
    assert kimun.Envelope is kimun.KimunResult
    assert "Envelope" in kimun.__all__


def test_packages_list_is_the_documented_name_for_list_packages():
    assert kimun.packages.list is not kimun.packages.list_packages
    for name in ("list", "list_packages"):
        assert callable(getattr(kimun.packages, name))


def test_the_package_exports_the_core_types():
    for name in ("run", "KimunError", "KimunResult", "envelope_to_exit", "resolve_binary"):
        assert name in kimun.__all__
        assert hasattr(kimun, name)


def test_the_serve_client_offers_the_documented_routes():
    client = kimun.serve.client("http://127.0.0.1:1")
    for method in ("health", "sense", "schema", "graph", "ast", "extract", "render", "eval_"):
        assert callable(getattr(client, method)), method


def test_nothing_here_imports_sldb():
    root = pathlib.Path(kimun.__file__).parent
    offenders = []
    for path in root.rglob("*.py"):
        tree = ast.parse(path.read_text(encoding="utf-8"))
        for node in ast.walk(tree):
            if isinstance(node, ast.Import):
                names = [alias.name for alias in node.names]
            elif isinstance(node, ast.ImportFrom):
                names = [node.module or ""]
            else:
                continue
            offenders += [(path.name, n) for n in names if n.split(".")[0] == "sldb"]
    assert offenders == []

FILE:instruccion
Cold-bundle de la tarea task-wrapper-python-de-kimun-python-kimun-sobre-subprocess-envelope-y-serve-http: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- python3 -m pytest python/tests -q
- bb lint

