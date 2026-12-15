"""`kimun search`: ranked lexical search over the graph's terms (docs/v2/06, K6).

The SDK `(search-terms query {:k n :class c})` over the command line
(`kimun search QUERY... [--k N] [--class C]`): Okapi BM25 over every graph
term (id, ancestors and mentioning propositions), deterministic. Answers
``{"query": ..., "hits": [{"id", "title", "score", "tags"}], "options": {...}}``
— `:title` prefers a declared title/label, `:tags` are the term's ancestors,
and `:class` keeps terms that are, descend from, or are instances of it.
Unlike `grep` (file text) this searches terms, so a consumer asks
``kimun.search.search("datalevin compact", project=root)`` instead of
guessing an exact term id for `about`.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional

from .cli import KimunResult, run


def search(query: str, project: Optional[str] = None, *, k: Optional[int] = None,
           klass: Optional[str] = None, binary: Optional[str] = None,
           timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun search QUERY... [--k N] [--class C]` -> {"query", "hits", "options"}."""
    argv = ["search", str(query),
            *(["--k", str(k)] if k is not None else []),
            *(["--class", str(klass)] if klass else [])]
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data
