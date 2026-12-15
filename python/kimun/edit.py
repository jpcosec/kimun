"""Exact replacements on an existing file: the `edit` command (docs/v2/18 §6).

Every call runs the CLI in the project and returns the command's `data`
(the edit result: `:matchers`, `:replacements`, `:diff`, `:activity`).
`edits` may be a list of `{"old": ..., "new": ..., "replace_all": ...}`
mappings (rendered as EDN) or a ready EDN string. The wrapper adds
argument building, nothing else.
"""

from __future__ import annotations

import json
from typing import Any, Mapping, Optional, Sequence, Union

from .cli import KimunResult, run


def _edn_string(value: str) -> str:
    # JSON string escaping is valid EDN string escaping for our purposes.
    return json.dumps(value, ensure_ascii=True)


def _edits_to_edn(edits: Union[str, Sequence[Mapping[str, Any]]]) -> str:
    if isinstance(edits, str):
        return edits
    parts = []
    for e in edits:
        part = "{:old %s :new %s" % (_edn_string(str(e["old"])), _edn_string(str(e["new"])))
        if e.get("replace_all") or e.get("replace-all?"):
            part += " :replace-all? true"
        parts.append(part + "}")
    return "[" + " ".join(parts) + "]"


def edit_file(path: str,
              edits: Union[str, Sequence[Mapping[str, Any]]],
              expected_hash: str, *,
              project: Optional[str] = None,
              binary: Optional[str] = None,
              timeout: float = 600.0,
              actor: Optional[str] = None,
              reason: Optional[str] = None,
              group: Optional[str] = None) -> Mapping[str, Any]:
    """`kimun edit FILE --edits EDN --expected-hash H [...]`.

    Applies the replacements atomically over one snapshot of the file;
    `expected_hash` (sha256 of the file as read) is required and a
    mismatch writes nothing. The edit is recorded as a provenance
    activity, revertable with `kimun.history.revert`.
    """
    argv = ["edit", str(path), "--edits", _edits_to_edn(edits),
            "--expected-hash", str(expected_hash)]
    if actor:
        argv += ["--actor", str(actor)]
    if reason:
        argv += ["--reason", str(reason)]
    if group:
        argv += ["--group", str(group)]
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data
