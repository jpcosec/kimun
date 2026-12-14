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
    """The drift `include check` reports, next to the paths the caller asked about.

    The command answers **counts by bucket**, not paths: its `:data` is
    `{:ok :staged? :findings {bucket -> count}}` (probed on this repo, 2026-12-13:
    `declared-missing`, `declared-not-in-store`, `declared-not-tracked`, `store-tracked`,
    `store-undeclared`, `tracked-undeclared`). So this answers what the surface can answer —
    whether the repo drifts at all, and how much per bucket — and echoes `asked` so the
    caller can log what it would have checked. It does **not** claim which of those paths
    disagree: that needs a per-path report the command does not produce today.

    Read-only: `include check` writes nothing.
    """
    data = check(project, binary=binary, timeout=timeout)
    findings = data.get("findings") or {}
    counts = {str(k): v for k, v in findings.items()} if isinstance(findings, dict) else {}
    return {"asked": [str(p) for p in paths],
            "ok": bool(data.get("ok")),
            "staged": bool(data.get("staged?")),
            "counts": counts,
            "drift": sum(v for v in counts.values() if isinstance(v, int))}
