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
