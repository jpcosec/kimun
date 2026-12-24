"""A fake `kimun` binary: a test double for the *process boundary*, nothing more.

Every wrapper in `kimun/` still runs a real subprocess and parses real JSON; the fake only
decides what that subprocess prints and which code it exits with, exactly as the real
binary would. Canned answers are keyed by argv so a test can assert the wrapper built the
right command line.
"""

from __future__ import annotations

import contextlib
import json
import os
import shutil
import socket
import stat
import sys
import tempfile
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


@pytest.fixture(autouse=True)
def service_dir(request, monkeypatch, tmp_path_factory):
    """A test of the real binary may launch a service: it gets its own
    `KIMUN_RESIDENT_DIR`, and what runs there is stopped when it ends."""
    if request.node.get_closest_marker("real") is None:
        yield None
        return
    # short: the socket path under it has a limit of about 100 characters
    rdir = Path(tempfile.mkdtemp(prefix="kr-"))
    monkeypatch.setenv("KIMUN_RESIDENT_DIR", str(rdir))
    try:
        yield rdir
    finally:
        for sock in rdir.glob("kimun-resident/*/s"):
            with contextlib.suppress(OSError), socket.socket(socket.AF_UNIX) as conn:
                conn.settimeout(10)
                conn.connect(str(sock))
                conn.sendall(b'{"op": "stop"}\n')
                conn.recv(4096)
        shutil.rmtree(rdir, ignore_errors=True)


def pytest_collection_modifyitems(config, items):
    """Marks the real-binary tests as skipped when `KIMUN_BIN` names no executable."""
    real = os.environ.get("KIMUN_BIN")
    if real and Path(real).is_file() and os.access(real, os.X_OK):
        return
    skip = pytest.mark.skip(reason="real-binary smoke: set KIMUN_BIN to an executable kimun")
    for item in items:
        if "real" in item.keywords:
            item.add_marker(skip)
