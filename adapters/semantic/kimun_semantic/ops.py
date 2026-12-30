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


def _sparql_store(data):
    """The pyoxigraph Store of ``data``: ``{format, text}``, or ``{format, sha256}``
    naming the text loaded last by the SHA-256 (hex) of its UTF-8. One Store is
    kept; a ``sha256`` that is not its own raises unknown-data."""
    fmt = _fmt(data)
    if "text" in data:
        text = _arg(data, "text")
        key = (hashlib.sha256(text.encode("utf-8")).hexdigest(), fmt)
    else:
        text = None
        key = (_arg(data, "sha256"), fmt)
    if _SPARQL_CACHE["key"] == key:
        return _SPARQL_CACHE["store"]
    if text is None:
        raise OpError("unknown-data", "no store loaded for that sha256; send the text")
    store = ox.Store()
    try:
        store.load(input=text, format=_OX_FORMATS[fmt])
    except Exception as e:  # noqa: BLE001
        raise OpError("parse-error", " ".join(str(e).split()) or type(e).__name__) from e
    _SPARQL_CACHE["key"] = key
    _SPARQL_CACHE["store"] = store
    return store


def sparql_op(args):
    """Executes read-only SPARQL query over ``data`` (``_sparql_store``) using pyoxigraph."""
    data = args.get("data")
    if not isinstance(data, dict):
        raise OpError("bad-request", "argument 'data' must be an object {format, text or sha256}")
    query = _arg(args, "query")
    if not query.strip():
        raise OpError("query-error", "SPARQL query must not be blank")
    verb = _sparql_verb(query)
    if verb in _UPDATE_VERBS:
        raise OpError("read-only", f"SPARQL update ({verb}) is forbidden in read-only mode")
    store = _sparql_store(data)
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


_GRAMMAR_NS = (
    "http://www.w3.org/1999/02/22-rdf-syntax-ns#",
    "http://www.w3.org/2000/01/rdf-schema#",
    "http://www.w3.org/2002/07/owl#",
    "http://www.w3.org/2001/XMLSchema#",
)


def _union(ds):
    g = Graph()
    for s, p, o, _g in ds.quads((None, None, None, None)):
        g.add((_norm_term(s), _norm_term(p), _norm_term(o)))
    return g


_RDF_TYPE = URIRef("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
_RDFS_SUBCLASS = URIRef("http://www.w3.org/2000/01/rdf-schema#subClassOf")
_RDFS_SUBPROP = URIRef("http://www.w3.org/2000/01/rdf-schema#subPropertyOf")
_RDFS_DOMAIN = URIRef("http://www.w3.org/2000/01/rdf-schema#domain")
_RDFS_RANGE = URIRef("http://www.w3.org/2000/01/rdf-schema#range")
_RDFS_RESOURCE = URIRef("http://www.w3.org/2000/01/rdf-schema#Resource")
_RDFS_CLASS = URIRef("http://www.w3.org/2000/01/rdf-schema#Class")
_OWL_EQUIV_CLASS = URIRef("http://www.w3.org/2002/07/owl#equivalentClass")
_OWL_EQUIV_PROP = URIRef("http://www.w3.org/2002/07/owl#equivalentProperty")
_OWL_INVERSE_OF = URIRef("http://www.w3.org/2002/07/owl#inverseOf")
_OWL_SAME_AS = URIRef("http://www.w3.org/2002/07/owl#sameAs")
_OWL_FUNCTIONAL = URIRef("http://www.w3.org/2002/07/owl#FunctionalProperty")
_OWL_SYMMETRIC = URIRef("http://www.w3.org/2002/07/owl#SymmetricProperty")
_OWL_TRANSITIVE = URIRef("http://www.w3.org/2002/07/owl#TransitiveProperty")

# Each rule is (name, conclusion, premises, distinct variable pairs): templates are
# triples whose string terms are variables. A deduced triple is explained by the
# first rule whose conclusion unifies with it and whose premises are all in the graph
# from a strictly earlier cycle (input and one-time triples are cycle 0), so no
# explanation is circular. Names are those of the OWL 2 RL / RDFS rule tables.
_OWL_RL_RULES = [
    ("cax-sco", ("?u", _RDF_TYPE, "?y"), [("?x", _RDFS_SUBCLASS, "?y"), ("?u", _RDF_TYPE, "?x")], []),
    ("cax-eqc1", ("?u", _RDF_TYPE, "?y"), [("?x", _OWL_EQUIV_CLASS, "?y"), ("?u", _RDF_TYPE, "?x")], []),
    ("cax-eqc2", ("?u", _RDF_TYPE, "?x"), [("?x", _OWL_EQUIV_CLASS, "?y"), ("?u", _RDF_TYPE, "?y")], []),
    ("prp-dom", ("?x", _RDF_TYPE, "?c"), [("?p", _RDFS_DOMAIN, "?c"), ("?x", "?p", "?y")], []),
    ("prp-rng", ("?y", _RDF_TYPE, "?c"), [("?p", _RDFS_RANGE, "?c"), ("?x", "?p", "?y")], []),
    ("prp-fp", ("?y1", _OWL_SAME_AS, "?y2"),
     [("?p", _RDF_TYPE, _OWL_FUNCTIONAL), ("?x", "?p", "?y1"), ("?x", "?p", "?y2")], [("?y1", "?y2")]),
    ("prp-inv1", ("?y", "?q", "?x"), [("?p", _OWL_INVERSE_OF, "?q"), ("?x", "?p", "?y")], []),
    ("prp-inv2", ("?x", "?p", "?y"), [("?p", _OWL_INVERSE_OF, "?q"), ("?y", "?q", "?x")], []),
    ("prp-spo1", ("?x", "?q", "?y"), [("?p", _RDFS_SUBPROP, "?q"), ("?x", "?p", "?y")], []),
    ("prp-eqp1", ("?x", "?q", "?y"), [("?p", _OWL_EQUIV_PROP, "?q"), ("?x", "?p", "?y")], []),
    ("prp-eqp2", ("?x", "?p", "?y"), [("?p", _OWL_EQUIV_PROP, "?q"), ("?x", "?q", "?y")], []),
    ("prp-symp", ("?y", "?p", "?x"), [("?p", _RDF_TYPE, _OWL_SYMMETRIC), ("?x", "?p", "?y")], []),
    ("prp-trp", ("?x", "?p", "?z"),
     [("?p", _RDF_TYPE, _OWL_TRANSITIVE), ("?x", "?p", "?y"), ("?y", "?p", "?z")], []),
    ("scm-sco", ("?c1", _RDFS_SUBCLASS, "?c3"),
     [("?c1", _RDFS_SUBCLASS, "?c2"), ("?c2", _RDFS_SUBCLASS, "?c3")], []),
    ("scm-spo", ("?p1", _RDFS_SUBPROP, "?p3"),
     [("?p1", _RDFS_SUBPROP, "?p2"), ("?p2", _RDFS_SUBPROP, "?p3")], []),
    ("scm-eqc1", ("?c1", _RDFS_SUBCLASS, "?c2"), [("?c1", _OWL_EQUIV_CLASS, "?c2")], []),
    ("scm-eqc2", ("?c2", _RDFS_SUBCLASS, "?c1"), [("?c1", _OWL_EQUIV_CLASS, "?c2")], []),
    ("scm-eqp1", ("?p1", _RDFS_SUBPROP, "?p2"), [("?p1", _OWL_EQUIV_PROP, "?p2")], []),
    ("scm-eqp2", ("?p2", _RDFS_SUBPROP, "?p1"), [("?p1", _OWL_EQUIV_PROP, "?p2")], []),
    ("eq-sym", ("?y", _OWL_SAME_AS, "?x"), [("?x", _OWL_SAME_AS, "?y")], []),
    ("eq-trans", ("?x", _OWL_SAME_AS, "?z"), [("?x", _OWL_SAME_AS, "?y"), ("?y", _OWL_SAME_AS, "?z")], []),
    ("eq-rep-s", ("?y", "?p", "?o"), [("?x", _OWL_SAME_AS, "?y"), ("?x", "?p", "?o")], []),
    ("eq-rep-p", ("?s", "?y", "?o"), [("?x", _OWL_SAME_AS, "?y"), ("?s", "?x", "?o")], []),
    ("eq-rep-o", ("?s", "?p", "?y"), [("?x", _OWL_SAME_AS, "?y"), ("?s", "?p", "?x")], []),
]

_RDFS_RULES = [
    ("rdfs2", ("?u", _RDF_TYPE, "?c"), [("?p", _RDFS_DOMAIN, "?c"), ("?u", "?p", "?v")], []),
    ("rdfs3", ("?v", _RDF_TYPE, "?c"), [("?p", _RDFS_RANGE, "?c"), ("?u", "?p", "?v")], []),
    ("rdfs5", ("?p1", _RDFS_SUBPROP, "?p3"),
     [("?p1", _RDFS_SUBPROP, "?p2"), ("?p2", _RDFS_SUBPROP, "?p3")], []),
    ("rdfs7", ("?u", "?p2", "?v"), [("?p1", _RDFS_SUBPROP, "?p2"), ("?u", "?p1", "?v")], []),
    ("rdfs9", ("?v", _RDF_TYPE, "?c2"), [("?c1", _RDFS_SUBCLASS, "?c2"), ("?v", _RDF_TYPE, "?c1")], []),
    ("rdfs11", ("?c1", _RDFS_SUBCLASS, "?c3"),
     [("?c1", _RDFS_SUBCLASS, "?c2"), ("?c2", _RDFS_SUBCLASS, "?c3")], []),
    ("rdfs8", ("?c", _RDFS_SUBCLASS, _RDFS_RESOURCE), [("?c", _RDF_TYPE, _RDFS_CLASS)], []),
]

_MISSING = object()


def _is_var(t):
    # exactly str: rdflib's URIRef/Literal subclass str and are constants here
    return type(t) is str


def _unify_term(tpl, term, binding):
    if _is_var(tpl):
        bound = binding.get(tpl, _MISSING)
        if bound is _MISSING:
            nb = dict(binding)
            nb[tpl] = term
            return nb
        return binding if bound == term else None
    return binding if tpl == term else None


def _unify_triple(tpl, triple, binding):
    for tt, term in zip(tpl, triple):
        binding = _unify_term(tt, term, binding)
        if binding is None:
            return None
    return binding


def _pattern(tpl, binding):
    """The `g.triples` pattern of template `tpl` under `binding` (unbound vars are None)."""
    pat = tuple((binding.get(t, _MISSING) if _is_var(t) else t) for t in tpl)
    return tuple(None if v is _MISSING else v for v in pat)


class _TripleIndex:
    """The triples of a graph, sorted, indexed by whichever positions a pattern binds.
    Each index is made the first time a pattern asks for it, so looking up a premise
    costs its answers and not a walk over the graph."""

    def __init__(self, g):
        self.triples = sorted(g, key=lambda tr: (str(tr[0]), str(tr[1]), str(tr[2])))
        self.indexes = {}

    def candidates(self, pattern):
        """The triples that match `pattern` (None where unbound), in sorted order."""
        bound = tuple(i for i, v in enumerate(pattern) if v is not None)
        if not bound:
            return self.triples
        if bound not in self.indexes:
            index = {}
            for tr in self.triples:
                index.setdefault(tuple(tr[i] for i in bound), []).append(tr)
            self.indexes[bound] = index
        return self.indexes[bound].get(tuple(pattern[i] for i in bound), [])


def _match_premises(index, cycles, max_cycle, premises, binding, distinct, remaining=None, chosen=None):
    """First premise assignment (as a list of triples, in `premises` order) whose
    triples are all in `index` from a cycle earlier than `max_cycle`, or None. At each
    step the remaining premise with the fewest candidate triples is matched first,
    so a wide premise is never scanned while a selective one is still pending."""
    if remaining is None:
        remaining = list(range(len(premises)))
    if chosen is None:
        chosen = [None] * len(premises)
    if not remaining:
        for a, b in distinct:
            va, vb = binding.get(a), binding.get(b)
            if va is not None and vb is not None and va == vb:
                return None
        return [chosen[i] for i in range(len(premises))]
    scanned = []
    for k in remaining:
        cands = index.candidates(_pattern(premises[k], binding))
        scanned.append((len(cands), k, cands))
    _n, i, cands = min(scanned, key=lambda sc: (sc[0], sc[1]))
    tpl = premises[i]
    rest = [k for k in remaining if k != i]
    for tr in cands:
        if cycles.get(tr, 0) >= max_cycle:
            continue
        nb = _unify_triple(tpl, tr, binding)
        if nb is None:
            continue
        found = _match_premises(index, cycles, max_cycle, premises, nb, distinct, rest,
                                chosen[:i] + [tr] + chosen[i + 1:])
        if found is not None:
            return found
    return None


def _rule_buckets(rules):
    """Rules bucketed by the constant predicate/object of their conclusion
    (None where the conclusion has a variable there), so explaining a triple only
    tries the rules whose conclusion can unify with it. Each bucket keeps the
    original rule order."""
    buckets = {}
    for i, (_name, conclusion, _premises, _distinct) in enumerate(rules):
        key = (conclusion[1] if not _is_var(conclusion[1]) else None,
               conclusion[2] if not _is_var(conclusion[2]) else None)
        buckets.setdefault(key, []).append((i, rules[i]))
    return buckets


def _explain(index, cycles, target, buckets):
    """The first rule of `buckets` that deduces `target` from premises in earlier cycles:
    ``{"rule": name, "premises": [triple, ...]}``, or None."""
    target_cycle = cycles.get(target, 0)
    _s, p, o = target
    candidates = (buckets.get((p, o), []) + buckets.get((p, None), [])
                  + buckets.get((None, o), []) + buckets.get((None, None), []))
    for _i, (name, conclusion, premises, distinct) in sorted(candidates, key=lambda c: c[0]):
        binding = _unify_triple(conclusion, target, {})
        if binding is None:
            continue
        found = _match_premises(index, cycles, target_cycle, premises, binding, distinct)
        if found is not None:
            return {"rule": name, "premises": found}
    return None


def _expand_traced(semantics_cls, g):
    """Runs owlrl's deductive closure of `g` through a subclass of `semantics_cls`
    that records, for every triple the closure added, the cycle it was added in
    (input and one-time triples count as cycle 0). Returns that instance."""
    import owlrl

    holder = {}

    class Traced(semantics_cls):
        def __init__(self, *a, **k):
            super().__init__(*a, **k)
            self._cycle = 0
            self.added_cycles = {}
            holder["sem"] = self

        def rules(self, t, cycle_num):
            self._cycle = cycle_num
            super().rules(t, cycle_num)

        def one_time_rules(self):
            self._cycle = 0
            super().one_time_rules()

        def store_triple(self, t):
            if not isinstance(t[1], Literal) and t not in self.destination and t not in self.graph:
                self.added_cycles[t] = self._cycle
            super().store_triple(t)

    owlrl.DeductiveClosure(Traced, axiomatic_triples=False, datatype_axioms=False).expand(g)
    return holder["sem"]


def _expl_term(triple):
    s, p, o = triple
    return {"s": _term_dict(_norm_term(s)), "p": _term_dict(_norm_term(p)), "o": _term_dict(_norm_term(o))}


def reason_op(args):
    """Runs owlrl's deductive closure (``profile`` "owlrl" or "rdfs", without
    axiomatic triples) over the union of the graphs of ``text`` and returns the
    sorted N-Triples lines of what it added (no triple with a blank node owlrl
    created, and no triple about an RDF/RDFS/OWL/XSD term absent from the
    input), plus ``explanations``: for each added triple the OWL 2 RL / RDFS rule
    name and the premise triples it was deduced from, when a covered rule
    explains it (an uncovered rule still yields the triple, without explanation)."""
    import owlrl

    text = _arg(args, "text")
    fmt = _fmt(args)
    profile = args.get("profile", "owlrl")
    if profile not in ("owlrl", "rdfs"):
        raise OpError("bad-request", f"argument 'profile' must be 'owlrl' or 'rdfs', got {profile!r}")
    g = _union(read(text, fmt))
    before = set(g)
    input_bnodes = {t for tr in before for t in tr if isinstance(t, BNode)}
    input_subjects = {s for s, _p, _o in before}
    semantics = owlrl.OWLRL_Semantics if profile == "owlrl" else owlrl.RDFS_Semantics
    sem = _expand_traced(semantics, g)
    cycles = sem.added_cycles
    buckets = _rule_buckets(_OWL_RL_RULES if profile == "owlrl" else _RDFS_RULES)
    out_g = Graph()
    closure_triple = {}  # what is answered (its literal normalized) -> what the closure added
    for s, p, o in g:
        if (s, p, o) in before:
            continue
        if isinstance(s, Literal):
            continue
        if any(isinstance(t, BNode) and t not in input_bnodes for t in (s, p, o)):
            continue
        if isinstance(s, URIRef) and str(s).startswith(_GRAMMAR_NS) and s not in input_subjects:
            continue
        if s == o and str(p) in ("http://www.w3.org/2002/07/owl#sameAs",
                                 "http://www.w3.org/2000/01/rdf-schema#subClassOf",
                                 "http://www.w3.org/2002/07/owl#equivalentClass",
                                 "http://www.w3.org/2000/01/rdf-schema#subPropertyOf",
                                 "http://www.w3.org/2002/07/owl#equivalentProperty"):
            continue
        answered = (s, p, _norm_term(o))
        out_g.add(answered)
        closure_triple.setdefault(answered, (s, p, o))
    raw = out_g.serialize(format="nt")
    text_nt = raw if isinstance(raw, str) else raw.decode("utf-8")
    lines = sorted(l for l in text_nt.splitlines() if l.strip())
    index = _TripleIndex(g)
    explanations = []
    for t in sorted(out_g, key=lambda tr: (tr[0].n3(), tr[1].n3(), tr[2].n3())):
        expl = _explain(index, cycles, closure_triple[t], buckets)
        if expl is not None:
            explanations.append({**_expl_term(t),
                                 "rule": expl["rule"],
                                 "premises": [_expl_term(p) for p in expl["premises"]]})
    return {"engine": f"owlrl {metadata.version('owlrl')}",
            "inferred": "".join(l + "\n" for l in lines),
            "explanations": explanations}


def _n3(term):
    return None if term is None else term.n3()


def validate_op(args):
    """Validates ``data`` against ``shapes`` (each ``{text, format}``) with pySHACL
    (no inference, advanced features on): ``conforms`` and every sh:result of the
    report (not the ones nested in sh:detail, SHACL Core 4.7.1) as ``{focus, path,
    value, severity, source_shape, constraint_component, message}`` (terms in N3),
    sorted."""
    import pyshacl
    from rdflib.namespace import SH

    sides = {}
    for key in ("data", "shapes"):
        side = args.get(key)
        if not isinstance(side, dict):
            raise OpError("bad-request", f"argument {key!r} must be an object {{text, format}}")
        sides[key] = _union(read(_arg(side, "text"), _fmt(side)))
    conforms, report, _text = pyshacl.validate(sides["data"], shacl_graph=sides["shapes"],
                                               inference="none", advanced=True)
    results = []
    for r in report.objects(predicate=SH.result):
        msg = report.value(r, SH.resultMessage)
        ss = report.value(r, SH.sourceShape)
        if isinstance(ss, BNode):
            ss = next((p for p in sides["shapes"].subjects(SH.property, ss) if isinstance(p, URIRef)), ss)
        results.append({
            "focus": _n3(report.value(r, SH.focusNode)),
            "path": _n3(report.value(r, SH.resultPath)),
            "value": _n3(report.value(r, SH.value)),
            "severity": _n3(report.value(r, SH.resultSeverity)),
            "source_shape": _n3(ss),
            "constraint_component": _n3(report.value(r, SH.sourceConstraintComponent)),
            "message": None if msg is None else str(msg),
        })
    results.sort(key=lambda d: tuple(str(d[k]) for k in ("focus", "path", "constraint_component", "value", "message")))
    return {"engine": f"pyshacl {metadata.version('pyshacl')}", "conforms": bool(conforms), "results": results}


OPS = {
    "reason": reason_op,
    "validate": validate_op,
    "health": health,
    "parse": parse,
    "serialize": serialize,
    "isomorphic": isomorphic_op,
    "triples": triples_op,
    "sparql": sparql_op,
}
"""Op name -> function of its args."""
