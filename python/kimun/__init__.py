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

from . import cli, declare, edit, graph, grep, history, include, ingest, models, packages, search, serve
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

__version__ = "2.0.0a3"

__all__ = [
    "BIN_ENV",
    "Envelope",
    "KimunError",
    "KimunResult",
    "__version__",
    "cli",
    "declare",
    "edit",
    "envelope_to_exit",
    "graph",
    "grep",
    "history",
    "include",
    "ingest",
    "models",
    "packages",
    "parse_envelope",
    "resolve_binary",
    "run",
    "search",
    "serve",
]
