"""`kimun grep`: content search over the project files (docs/v2/06, `grep`).

The consumer's `rg` replacement, in the SDK/CLI (`kimun grep PATTERN
[--glob G]... [--literal] [--ignore-case] [--context N] [--limit N]`): pure
Clojure over the project files (git tracked plus untracked non-ignored),
binary files skipped, read-only. Answers `{matches, files-searched,
truncated}` — each match `{path, line, column, text, before, after}` — in
(path, line) order. A bad regex reaches Python as `KimunError` (`cli/usage`).

Sketch of the consumer legos swap (18 §6): ``kimun.grep.grep("needle",
project=root, glob=["src/**/*.py"], limit=20)`` instead of shelling to `rg`.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional, Sequence, Union

from .cli import KimunResult, run


def grep(pattern: str, project: Optional[str] = None, *, glob: Union[str, Sequence[str], None] = None,
         literal: bool = False, ignore_case: bool = False, context: Optional[int] = None,
         limit: Optional[int] = None, binary: Optional[str] = None,
         timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun grep PATTERN [--glob G]... [--literal] [--ignore-case] [--context N] [--limit N]`."""
    globs = [glob] if isinstance(glob, str) else list(glob or [])
    argv = ["grep",
            *[item for g in globs for item in ("--glob", g)],
            *(["--literal"] if literal else []),
            *(["--ignore-case"] if ignore_case else []),
            *(["--context", str(context)] if context is not None else []),
            *(["--limit", str(limit)] if limit is not None else []),
            "--", str(pattern)]
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data
