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

    Mirrors `kimun.envelope.core/exit-code`, so a caller gets the same number the process
    would have exited with.
    """
    if envelope.get("ok"):
        return 0
    exit_code = envelope.get("exit")
    return 70 if exit_code is None else int(exit_code)


def _installed() -> bool:
    """Whether `kimun` on `PATH` would be the binary of *this* checkout.

    True when the package is a real installation (site-packages, no `bin/kimun` next to it),
    which is when `PATH` is the deployment's answer.
    """
    return not (_DEV_BIN.is_file() and os.access(_DEV_BIN, os.X_OK))


def resolve_binary(binary: Optional[str] = None) -> str:
    """The binary to run, in the documented order.

    1. the `binary` argument;
    2. `$KIMUN_BIN`;
    3. `kimun` on `PATH` **when this package is installed** — that is the deployment's
       binary;
    4. this checkout's `bin/kimun`, which comes *before* `PATH` when the package lives in a
       kimun checkout: the wrapper you are developing must talk to the code you are
       developing, not to a stale bundle somebody installed earlier (alpha.1's silent
       `include check` is the case that proved it).

    Raises `FileNotFoundError` when none of them is an executable file.
    """
    checkout = str(_DEV_BIN) if not _installed() else None
    candidates: list[Optional[str]] = [
        binary,
        os.environ.get(BIN_ENV),
        None if checkout else shutil.which("kimun"),
        checkout or str(_DEV_BIN),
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
        # A binary that says nothing at all is not the same failure as one that says
        # something unparseable: the first is usually a different (older) kimun than the
        # one meant, so name it instead of blaming the JSON. `include check` of the
        # 2.0.0-alpha.1 bundle exits 0 with an empty stdout for exactly this reason.
        empty = not (completed.stdout or "").strip()
        raise KimunError(
            "cli/unexpected",
            (f"{executable} wrote nothing on stdout (exit {completed.returncode}): this is"
             " not a kimun that answers envelopes, so pin KIMUN_BIN to the binary meant")
            if empty else
            f"no JSON envelope on stdout (exit {completed.returncode})",
            {"argv": full[1:], "binary": executable, "empty-stdout": empty,
             "stderr": completed.stderr.strip()[:2000]},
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
