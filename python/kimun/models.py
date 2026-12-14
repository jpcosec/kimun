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
