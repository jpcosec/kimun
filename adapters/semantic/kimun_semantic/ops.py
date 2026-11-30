"""The operations of the adapter: health, parse, serialize and isomorphic.

Every op takes the ``args`` dict of a request and returns the ``result`` dict,
or raises ``OpError`` with the error type of the protocol.
"""

import os
import platform
from importlib import metadata

from rdflib import Dataset, Graph
from rdflib.compare import graph_diff, isomorphic, to_isomorphic
from rdflib.graph import DATASET_DEFAULT_GRAPH_ID

FORMATS = {"turtle": "turtle", "trig": "trig", "nquads": "nquads", "nt": "nt", "xml": "xml"}
"""Protocol format name -> rdflib format name."""

LINE_FORMATS = {"nquads", "nt"}
"""Formats with one statement per line, whose bad line is found by reading each."""

MAX_DIFF = 50
"""Most N-Quads lines an isomorphic answer lists on each side."""


class OpError(Exception):
    """An error of the protocol: ``kind`` is its type, ``line`` the 1-based line or None."""

    def __init__(self, kind, message, line=None):
        super().__init__(message)
        self.kind = kind
        self.line = line


def _arg(args, key, kind=str):
    value = args.get(key)
    if not isinstance(value, kind):
        raise OpError("bad-request", f"argument {key!r} must be a {kind.__name__}, got {value!r}")
    return value


def _fmt(args, key="format"):
    name = _arg(args, key)
    if name not in FORMATS:
        raise OpError("bad-request",
                      f"argument {key!r} must be one of {', '.join(sorted(FORMATS))}, got {name!r}")
    return name


def _bad_line(text, fmt):
    """1-based number of the first line of ``text`` that does not read alone, or None."""
    for n, line in enumerate(text.split("\n"), start=1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        try:
            Dataset().parse(data=line + "\n", format=FORMATS[fmt])
        except Exception:  # noqa: BLE001 - any failure marks the line
            return n
    return None


def _error_line(exc, text, fmt):
    lines = getattr(exc, "lines", None)
    if isinstance(lines, int):
        return lines + 1
    get_line = getattr(exc, "getLineNumber", None)
    if callable(get_line):
        return get_line()
    if fmt in LINE_FORMATS:
        return _bad_line(text, fmt)
    return None


def read(text, fmt):
    """The rdflib Dataset of ``text`` in protocol format ``fmt``; raises parse-error."""
    ds = Dataset()
    try:
        ds.parse(data=text, format=FORMATS[fmt])
    except Exception as e:  # noqa: BLE001 - every parser failure is a parse-error
        message = " ".join(str(e).split()) or type(e).__name__
        raise OpError("parse-error", message, _error_line(e, text, fmt)) from e
    return ds


def _named(ds):
    """Sorted IRIs of the named graphs of ``ds`` that hold a triple."""
    return sorted(str(g.identifier) for g in ds.graphs()
                  if g.identifier != DATASET_DEFAULT_GRAPH_ID and len(g) > 0)


def _graph(ds, name):
    """A plain Graph with the triples of graph ``name`` (None: the default graph) of ``ds``."""
    g = Graph()
    ident = DATASET_DEFAULT_GRAPH_ID if name is None else name
    for t in ds.graph(ident).triples((None, None, None)):
        g.add(t)
    return g


def _nquad(triple, name):
    s, p, o = triple
    label = "" if name is None else f" <{name}>"
    return f"{s.n3()} {p.n3()} {o.n3()}{label} ."


def health(_args):
    """Versions of Python and of the four engines, and the process id."""
    return {"python": platform.python_version(),
            "rdflib": metadata.version("rdflib"),
            "owlrl": metadata.version("owlrl"),
            "pyshacl": metadata.version("pyshacl"),
            "pyoxigraph": metadata.version("pyoxigraph"),
            "pid": os.getpid()}


def parse(args):
    """Reads ``text`` in ``format``: the number of triples and the named graphs."""
    text = _arg(args, "text")
    fmt = _fmt(args)
    ds = read(text, fmt)
    return {"triples": len(ds), "graphs": _named(ds)}


def serialize(args):
    """Reads ``text`` in ``from`` and writes it in ``to``. A triple format gets
    the union of every graph."""
    text = _arg(args, "text")
    src = _fmt(args, "from")
    dst = _fmt(args, "to")
    ds = read(text, src)
    if dst in ("trig", "nquads"):
        out = ds.serialize(format=FORMATS[dst])
    else:
        union = Graph()
        for s, p, o, _g in ds.quads((None, None, None, None)):
            union.add((s, p, o))
        out = union.serialize(format=FORMATS[dst])
    return {"text": out if isinstance(out, str) else out.decode("utf-8")}


def isomorphic_op(args):
    """Compares two texts graph by graph (rdflib.compare.isomorphic); what one
    has and the other lacks comes as N-Quads lines (graph_diff), at most
    ``MAX_DIFF`` sorted lines per side."""
    sides = []
    for key in ("a", "b"):
        side = args.get(key)
        if not isinstance(side, dict):
            raise OpError("bad-request", f"argument {key!r} must be an object {{text, format}}")
        sides.append(read(_arg(side, "text"), _fmt(side)))
    a, b = sides
    names = sorted(set(_named(a)) | set(_named(b)))
    only_a, only_b = [], []
    same = True
    for name in [None] + names:
        ga, gb = _graph(a, name), _graph(b, name)
        if isomorphic(ga, gb):
            continue
        same = False
        _both, first, second = graph_diff(to_isomorphic(ga), to_isomorphic(gb))
        only_a.extend(_nquad(t, name) for t in first)
        only_b.extend(_nquad(t, name) for t in second)
    return {"isomorphic": same,
            "only_a": sorted(only_a)[:MAX_DIFF],
            "only_b": sorted(only_b)[:MAX_DIFF]}


OPS = {"health": health, "parse": parse, "serialize": serialize, "isomorphic": isomorphic_op}
"""Op name -> function of its args."""
