"""The `graph` group of a project (docs/v2/06): the propositions as nodes and links.

The fifteen subcommands the CLI serves (`data`, `cycles`, `node`, `edges-from`,
`edges-to`, `neighbors`, `descendants`, `parent`, `roots`, `find`, `export`, `path`,
`order`, `components`, `similar`) and the same answer each one gives over HTTP
(`/api/graph*`, see `kimun.serve`). Every call
runs the CLI in the project and returns the command's `data`; a usage mistake the
CLI rejects (a missing `NODE`, a traversal without `--relation`) surfaces as
`KimunError` with its `:exit`.
"""

from __future__ import annotations

from typing import Any, Mapping, Optional

from .cli import KimunResult, run


def _data(argv: list, *, project: Optional[str], binary: Optional[str],
          timeout: float) -> Mapping[str, Any]:
    result: KimunResult = run(argv, project=project, binary=binary, timeout=timeout)
    return result.data


def _flag(name: str, value: Any) -> list:
    return [name, str(value)] if value is not None else []


def data(project: Optional[str] = None, *, relation: Optional[str] = None,
         kind: Optional[str] = None, limit: Optional[int] = None,
         binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph data [--relation R] [--kind K] [--limit N]`: the nodes and edges."""
    argv = ["graph", "data", *_flag("--relation", relation), *_flag("--kind", kind),
            *_flag("--limit", limit)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def cycles(project: Optional[str] = None, *, relation: Optional[str] = None,
           limit: Optional[int] = None, binary: Optional[str] = None,
           timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph cycles [--relation R] [--limit N]`: the relations that close a cycle."""
    argv = ["graph", "cycles", *_flag("--relation", relation), *_flag("--limit", limit)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def node(node_id: str, project: Optional[str] = None, *, binary: Optional[str] = None,
         timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph node ID`: one node with what leaves and reaches it."""
    return _data(["graph", "node", str(node_id)], project=project, binary=binary,
                 timeout=timeout)


def edges_from(node_id: str, project: Optional[str] = None, *,
               binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph edges-from NODE`: the propositions whose subject is NODE."""
    return _data(["graph", "edges-from", str(node_id)], project=project, binary=binary,
                 timeout=timeout)


def edges_to(node_id: str, project: Optional[str] = None, *,
             binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph edges-to NODE`: the propositions whose object is NODE."""
    return _data(["graph", "edges-to", str(node_id)], project=project, binary=binary,
                 timeout=timeout)


def neighbors(node_id: str, project: Optional[str] = None, *, relation: Optional[str] = None,
              binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph neighbors NODE [--relation R]`: the propositions of a node."""
    argv = ["graph", "neighbors", str(node_id), *_flag("--relation", relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def descendants(node_id: str, project: Optional[str] = None, *, relation: str,
                binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph descendants NODE --relation R`: the transitive closure of R from NODE."""
    argv = ["graph", "descendants", str(node_id), "--relation", str(relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def parent(node_id: str, project: Optional[str] = None, *, relation: str,
           binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph parent NODE --relation R`: the nodes that reach NODE in one step over R."""
    argv = ["graph", "parent", str(node_id), "--relation", str(relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def roots(project: Optional[str] = None, *, relation: str,
          binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph roots --relation R`: the tops of relation R."""
    argv = ["graph", "roots", "--relation", str(relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def find(text: str, project: Optional[str] = None, *, kind: Optional[str] = None,
         limit: Optional[int] = None, binary: Optional[str] = None,
         timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph find TEXT [--kind K] [--limit N]`: nodes whose ID or label holds TEXT."""
    argv = ["graph", "find", str(text), *_flag("--kind", kind), *_flag("--limit", limit)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def path(from_: str, to: str, project: Optional[str] = None, *,
         relation: Optional[str] = None, directed: bool = False,
         binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph path FROM TO [--relation R] [--directed]`: the shortest path between them.

    `path` is nil when there is none; `length` is the number of hops (nil too).
    """
    argv = ["graph", "path", str(from_), str(to), *_flag("--relation", relation),
            *(["--directed"] if directed else [])]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def order(project: Optional[str] = None, *, relation: Optional[str] = None,
          binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph order [--relation R]`: dependency layers (`layers`, `order`).

    A cycle is not an answer: the CLI fails with `graph/cycle` (exit 3), raised here as
    `KimunError`.
    """
    argv = ["graph", "order", *_flag("--relation", relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def components(project: Optional[str] = None, *, relation: Optional[str] = None,
               binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph components [--relation R]`: weakly connected components and isolated nodes."""
    argv = ["graph", "components", *_flag("--relation", relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def similar(node_id: str, project: Optional[str] = None, *, relation: Optional[str] = None,
            limit: Optional[int] = None, binary: Optional[str] = None,
            timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph similar ID [--relation R] [--limit N]`: nodes that share targets with ID."""
    argv = ["graph", "similar", str(node_id), *_flag("--relation", relation),
            *_flag("--limit", limit)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def export(project: Optional[str] = None, *, relation: Optional[str] = None,
           output: Optional[str] = None, binary: Optional[str] = None,
           timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph export [-o FILE] [--relation R]`: the graph as a node-link map.

    With `output`, the CLI writes the file under the project root and the answer says
    `{path, nodes, links}`; without it the answer carries `{nodes, links, graph}`.
    """
    argv = ["graph", "export", *_flag("--relation", relation), *_flag("-o", output)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def path(source: str, target: str, project: Optional[str] = None, *,
         relation: Optional[str] = None, directed: bool = False,
         binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph path FROM TO [--relation R] [--directed]`: the shortest path."""
    argv = ["graph", "path", str(source), str(target),
            *_flag("--relation", relation), *(["--directed"] if directed else [])]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def order(project: Optional[str] = None, *, relation: Optional[str] = None,
          binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph order [--relation R]`: dependency layers of the graph."""
    argv = ["graph", "order", *_flag("--relation", relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def components(project: Optional[str] = None, *, relation: Optional[str] = None,
               binary: Optional[str] = None, timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph components [--relation R]`: components and isolated nodes."""
    argv = ["graph", "components", *_flag("--relation", relation)]
    return _data(argv, project=project, binary=binary, timeout=timeout)


def similar(node_id: str, project: Optional[str] = None, *, relation: Optional[str] = None,
            limit: Optional[int] = None, binary: Optional[str] = None,
            timeout: float = 600.0) -> Mapping[str, Any]:
    """`kimun graph similar ID [--relation R] [--limit N]`: nodes sharing targets."""
    argv = ["graph", "similar", str(node_id), *_flag("--relation", relation),
            *_flag("--limit", limit)]
    return _data(argv, project=project, binary=binary, timeout=timeout)
