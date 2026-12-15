"""Provenance and revert for every write: the `history` group (docs/v2/18 §6).

Every call runs the CLI in the project and returns the command's `data`: the
recorded activities, one activity, or the result of a revert. The wrapper adds
argument building, nothing else.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional, Sequence

from .cli import KimunResult, run

_list = list  # `list` below is the history verb, not the builtin


def _data(argv: Sequence[str], *, project: Optional[str], binary: Optional[str],
          timeout: float) -> Mapping[str, Any]:
    result: KimunResult = run(_list(argv), project=project, binary=binary, timeout=timeout)
    return result.data


def list(project: Optional[str] = None, *, binary: Optional[str] = None,
         timeout: float = 600.0, group: Optional[str] = None,
         actor: Optional[str] = None, path: Optional[str] = None,
         since: Optional[str] = None) -> Mapping[str, Any]:
    """`kimun history list [--group G] [--actor A] [--path P] [--since ISO]`.

    The provenance activities every write records, oldest first.
    """
    argv = ["history", "list"]
    if group:
        argv += ["--group", str(group)]
    if actor:
        argv += ["--actor", str(actor)]
    if path:
        argv += ["--path", str(path)]
    if since:
        argv += ["--since", str(since)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def show(activity_id: str, project: Optional[str] = None, *,
         binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun history show ID`: one recorded activity by id."""
    return _data(["history", "show", str(activity_id)],
                 project=project, binary=binary, timeout=timeout)


def revert(target: Any = None, project: Optional[str] = None, *,
           binary: Optional[str] = None, timeout: float = 600.0,
           group: Optional[str] = None, actor: Optional[str] = None,
           reason: Optional[str] = None) -> Mapping[str, Any]:
    """`kimun history revert ID | --group G`: revert activities LIFO.

    `target` is an activity id (or `group=` names a whole group). A conflict
    writes nothing and surfaces as `KimunError` carrying the per-file diffs.
    """
    if group:
        argv = ["history", "revert", "--group", str(group)]
    else:
        argv = ["history", "revert", str(target)]
    if actor:
        argv += ["--actor", str(actor)]
    if reason:
        argv += ["--reason", str(reason)]
    return _data(argv, project=project, binary=binary, timeout=timeout)
