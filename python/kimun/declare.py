"""Declarations of a project: the `declare` group (docs/v2/18 §1, §6).

Every call runs the CLI in the project and returns the command's `data`: propositions,
relations, anchors, terms or generated files, as the CLI renders them. The wrapper adds
argument building, nothing else.
"""

from __future__ import annotations

import json
from typing import Any, Mapping, Optional, Sequence, Union

from .cli import KimunResult, run


def _s(value: Any) -> str:
    """A Clojure string literal for `value` (JSON escapes read the same in EDN)."""
    return json.dumps(str(value))


def _opts_sexpr(opts: Mapping[str, Any]) -> str:
    parts = []
    for key, value in opts.items():
        if value is not None:
            parts.append(f":{key} {_s(value)}")
    return "{" + " ".join(parts) + "}" if parts else "{}"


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


def remove(form: str, to: Optional[str] = None, *, project: Optional[str] = None,
           binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun declare remove --to FILE FORM`: takes the matching top-level form out.

    The CLI refuses to write when the project no longer evaluates without that form, so a
    failed removal surfaces as `KimunError` and the file keeps its previous text.
    """
    argv = ["declare", "remove", "--to", str(to), str(form)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def assert_(prop: Mapping[str, Any], *, project: Optional[str] = None,
              binary: Optional[str] = None, timeout: float = 600.0,
              by: Optional[str] = None, reason: Optional[str] = None,
              group: Optional[str] = None, context: Optional[str] = None,
              to: Optional[str] = None) -> Mapping[str, Any]:
    """SDK `(assert! {:r :a :b} opts)` via `kimun eval`: persist a session assertion.

    `prop` is `{"r": relation, "a": node, "b": node}`; a plain string node is a
    term. The proposition is declared (signed) in the file of its context and
    survives `reload!`; the returned data is the eval envelope's, whose `value`
    carries `:persisted`, `:id`, `:proposition` and `:activity`.
    """
    def node(v: Any) -> str:
        return f"{{:term {_s(v)}}}" if isinstance(v, str) else _s(v)
    expr = (f"(assert! {{:r {_s(prop['r'])} :a {node(prop['a'])} :b {node(prop['b'])}}} "
            f"{_opts_sexpr({'by': by, 'reason': reason, 'group': group, 'context': context, 'to': to})})")
    return _data(["eval", "--", expr], project=project, binary=binary, timeout=timeout)


def retract(prop_id: Union[str, Mapping[str, Any]], *, project: Optional[str] = None,
            binary: Optional[str] = None, timeout: float = 600.0,
            by: Optional[str] = None, reason: Optional[str] = None,
            group: Optional[str] = None) -> Mapping[str, Any]:
    """SDK `(retract! prop-id opts)` via `kimun eval`: remove a persisted proposition.

    Takes the proposition id (with or without the `prop:` prefix); a session-only
    proposition fails with `persist/not-persisted`.
    """
    pid = _s(prop_id["id"] if isinstance(prop_id, Mapping) else prop_id)
    expr = f"(retract! {pid} {_opts_sexpr({'by': by, 'reason': reason, 'group': group})})"
    return _data(["eval", "--", expr], project=project, binary=binary, timeout=timeout)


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
