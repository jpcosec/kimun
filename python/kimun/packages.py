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
