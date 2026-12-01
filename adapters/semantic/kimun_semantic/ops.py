"""The operations of the adapter: health, parse, serialize and isomorphic.

Every op takes the ``args`` dict of a request and returns the ``result`` dict,
or raises ``OpError`` with the error type of the protocol.
"""

import hashlib
import os
import platform
import re
from importlib import metadata

import pyoxigraph as ox
from rdflib import BNode, Dataset, Graph, Literal, URIRef
from rdflib.compare import graph_diff, isomorphic, to_isomorphic
from rdflib.graph import DATASET_DEFAULT_GRAPH_ID

FORMATS = {"turtle": "turtle", "trig": "trig", "nquads": "nquads", "nt": "nt", "xml": "xml"}
"""Protocol format name -> rdflib format name."""

LINE_FORMATS = {"nquads", "nt"}
"""Formats with one statement per line, whose bad line is found by reading each."""

XSD_STRING = URIRef("http://www.w3.org/2001/XMLSchema#string")
"""Datatype IRI of xsd:string, equivalent to a plain literal under RDF 1.1."""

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


def _norm_term(term):
    """Normalizes explicit xsd:string literals to RDF 1.1 untyped string literals."""
    if isinstance(term, Literal) and term.datatype == XSD_STRING:
        return Literal(str(term))
    return term


def _graph(ds, name):
    """A plain Graph with the normalized triples of graph ``name`` (None: the default graph) of ``ds``."""
    g = Graph()
    ident = DATASET_DEFAULT_GRAPH_ID if name is None else name
    for s, p, o in ds.graph(ident).triples((None, None, None)):
        g.add((_norm_term(s), _norm_term(p), _norm_term(o)))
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


def _term_dict(term):
    if isinstance(term, URIRef):
        return {"iri": str(term)}
    if isinstance(term, BNode):
        return {"bnode": str(term)}
    if isinstance(term, Literal):
        return {
            "literal": str(term),
            "datatype": str(term.datatype) if term.datatype is not None else None,
            "lang": term.language if term.language is not None else None,
        }
    raise OpError("internal", f"unexpected RDF term {term!r}")


def triples_op(args):
    """Reads ``text`` in ``format`` and returns all distinct triples sorted by
    N-Triples form as ``{"triples": [{"s": T, "p": T, "o": T}]}``."""
    text = _arg(args, "text")
    fmt = _fmt(args)
    ds = read(text, fmt)
    unique = {(s, p, o) for s, p, o, _g in ds.quads((None, None, None, None))}
    ordered = sorted(unique, key=lambda t: (t[0].n3(), t[1].n3(), t[2].n3()))
    return {
        "triples": [
            {"s": _term_dict(s), "p": _term_dict(p), "o": _term_dict(o)}
            for s, p, o in ordered
        ]
    }


_OX_FORMATS = {
    "trig": ox.RdfFormat.TRIG,
    "turtle": ox.RdfFormat.TURTLE,
    "nquads": ox.RdfFormat.N_QUADS,
    "nt": ox.RdfFormat.N_TRIPLES,
    "xml": ox.RdfFormat.RDF_XML,
}
_UPDATE_VERBS = {"INSERT", "DELETE", "LOAD", "CLEAR", "CREATE", "DROP", "COPY", "MOVE", "ADD"}
_SPARQL_CACHE = {"key": None, "store": None}
_PROLOGUE_RE = re.compile(
    r"^\s*(?:BASE\s*<[^>]*>|PREFIX\s+[A-Za-z0-9_.\-]*:\s*<[^>]*>)\s*",
    re.IGNORECASE,
)


def _sparql_verb(query):
    """Extracts the leading SPARQL keyword after stripping comments and BASE/PREFIX prologue."""
    lines = []
    for line in query.splitlines():
        stripped = line.lstrip()
        if stripped.startswith("#"):
            continue
        lines.append(line)
    rest = "\n".join(lines).lstrip()
    while True:
        if rest.startswith("#"):
            nl = rest.find("\n")
            rest = "" if nl == -1 else rest[nl + 1 :].lstrip()
            continue
        m = _PROLOGUE_RE.match(rest)
        if not m:
            break
        rest = rest[m.end() :].lstrip()
    m = re.match(r"([A-Za-z]+)", rest)
    return m.group(1).upper() if m else ""


def _ox_term(term):
    if isinstance(term, ox.NamedNode):
        return {"iri": term.value}
    if isinstance(term, ox.BlankNode):
        return {"bnode": term.value}
    if isinstance(term, ox.Literal):
        dt = None
        if term.language is None and term.datatype is not None and term.datatype.value != str(XSD_STRING):
            dt = term.datatype.value
        return {"literal": term.value, "datatype": dt, "lang": term.language}
    raise OpError("internal", f"unexpected pyoxigraph term {term!r}")


def _sparql_store(text, fmt):
    """Returns a cached pyoxigraph Store keyed by (sha256(text), fmt)."""
    digest = hashlib.sha256(text.encode("utf-8")).hexdigest()
    key = (digest, fmt)
    if _SPARQL_CACHE["key"] == key and _SPARQL_CACHE["store"] is not None:
        return _SPARQL_CACHE["store"]
    store = ox.Store()
    try:
        store.load(input=text, format=_OX_FORMATS[fmt])
    except Exception as e:  # noqa: BLE001
        raise OpError("parse-error", " ".join(str(e).split()) or type(e).__name__) from e
    _SPARQL_CACHE["key"] = key
    _SPARQL_CACHE["store"] = store
    return store


def sparql_op(args):
    """Executes read-only SPARQL query over ``data`` ``{text, format}`` using pyoxigraph."""
    data = args.get("data")
    if not isinstance(data, dict):
        raise OpError("bad-request", "argument 'data' must be an object {text, format}")
    text = _arg(data, "text")
    fmt = _fmt(data)
    query = _arg(args, "query")
    if not query.strip():
        raise OpError("query-error", "SPARQL query must not be blank")
    verb = _sparql_verb(query)
    if verb in _UPDATE_VERBS:
        raise OpError("read-only", f"SPARQL update ({verb}) is forbidden in read-only mode")
    store = _sparql_store(text, fmt)
    try:
        res = store.query(query, use_default_graph_as_union=True)
    except Exception as e:  # noqa: BLE001
        raise OpError("query-error", " ".join(str(e).split()) or type(e).__name__) from e
    engine_ver = f"pyoxigraph {metadata.version('pyoxigraph')}"
    if isinstance(res, ox.QuerySolutions):
        vars_ = [v.value for v in res.variables]
        rows = [
            {v.value: _ox_term(row[v]) for v in res.variables if row[v] is not None}
            for row in res
        ]
        return {"engine": engine_ver, "form": "select", "vars": vars_, "rows": rows}
    if isinstance(res, ox.QueryBoolean):
        return {"engine": engine_ver, "form": "ask", "boolean": bool(res)}
    if isinstance(res, ox.QueryTriples):
        form = "describe" if verb == "DESCRIBE" else "construct"
        lines = sorted({f"{t.subject} {t.predicate} {t.object} ." for t in res})
        triples_text = ("\n".join(lines) + "\n") if lines else ""
        return {"engine": engine_ver, "form": form, "triples": triples_text}
    raise OpError("internal", f"unexpected query result type {type(res).__name__}")


OPS = {
    "health": health,
    "parse": parse,
    "serialize": serialize,
    "isomorphic": isomorphic_op,
    "triples": triples_op,
    "sparql": sparql_op,
}
"""Op name -> function of its args."""
