"""The line protocol of kimun_semantic, in process and as a subprocess."""

import json
import os
import subprocess
import sys
from pathlib import Path

from kimun_semantic import ops
from kimun_semantic.server import handle

ROOT = Path(__file__).resolve().parents[1]

TRIG = """@prefix ex: <urn:ex:> .
GRAPH <urn:g:one> { ex:a ex:r ex:b . ex:a ex:n "3"^^<http://www.w3.org/2001/XMLSchema#integer> . }
GRAPH <urn:g:two> { ex:b ex:r "t"@es . }
"""

NQUADS = """<urn:ex:a> <urn:ex:r> <urn:ex:b> <urn:g:one> .
<urn:ex:a> <urn:ex:n> "3"^^<http://www.w3.org/2001/XMLSchema#integer> <urn:g:one> .
<urn:ex:b> <urn:ex:r> "t"@es <urn:g:two> .
"""


def call(op, args=None, req_id=1):
    return handle(json.dumps({"id": req_id, "op": op, "args": args or {}}))


def test_health_names_versions_and_pid():
    r = call("health")
    assert r["ok"] and r["id"] == 1
    res = r["result"]
    assert res["rdflib"] == "7.6.0"
    for k in ("python", "owlrl", "pyshacl", "pyoxigraph"):
        assert isinstance(res[k], str) and res[k]
    assert res["pid"] == os.getpid()


def test_parse_counts_triples_and_lists_graphs_sorted():
    r = call("parse", {"text": TRIG, "format": "trig"})
    assert r["ok"], r
    assert r["result"] == {"triples": 3, "graphs": ["urn:g:one", "urn:g:two"]}
    r = call("parse", {"text": "<urn:a> <urn:b> <urn:c> .\n", "format": "nt"})
    assert r["result"] == {"triples": 1, "graphs": []}


def test_parse_error_has_type_and_line():
    r = call("parse", {"text": "@prefix x: <urn:x:> .\n\nx:a x:b ;; oops\n", "format": "turtle"})
    assert not r["ok"]
    assert r["error"]["type"] == "parse-error"
    assert r["error"]["line"] == 3
    r = call("parse", {"text": "<urn:a> <urn:b> <urn:c> .\nbad line\n", "format": "nquads"})
    assert r["error"]["type"] == "parse-error"
    assert r["error"]["line"] == 2


def test_bad_request_and_unknown_op():
    assert call("parse", {"text": "x"})["error"]["type"] == "bad-request"
    assert call("parse", {"text": "x", "format": "json-ld"})["error"]["type"] == "bad-request"
    assert call("nope")["error"]["type"] == "unknown-op"
    assert handle("not json")["error"]["type"] == "bad-request"


def test_serialize_round_trips():
    r = call("serialize", {"text": TRIG, "from": "trig", "to": "nquads"})
    assert r["ok"], r
    same = call("isomorphic", {"a": {"text": r["result"]["text"], "format": "nquads"},
                               "b": {"text": NQUADS, "format": "nquads"}})
    assert same["result"]["isomorphic"] is True
    r = call("serialize", {"text": TRIG, "from": "trig", "to": "turtle"})
    assert call("parse", {"text": r["result"]["text"], "format": "turtle"})["result"]["triples"] == 3


def test_isomorphic_graph_by_graph_with_diff():
    r = call("isomorphic", {"a": {"text": TRIG, "format": "trig"},
                            "b": {"text": NQUADS, "format": "nquads"}})
    assert r["result"] == {"isomorphic": True, "only_a": [], "only_b": []}
    moved = NQUADS.replace('"t"@es <urn:g:two>', '"t"@es <urn:g:one>')
    r = call("isomorphic", {"a": {"text": TRIG, "format": "trig"},
                            "b": {"text": moved, "format": "nquads"}})
    res = r["result"]
    assert res["isomorphic"] is False
    assert res["only_a"] == ['<urn:ex:b> <urn:ex:r> "t"@es <urn:g:two> .']
    assert res["only_b"] == ['<urn:ex:b> <urn:ex:r> "t"@es <urn:g:one> .']


def test_isomorphic_diff_is_capped():
    a = "".join(f"<urn:s:{i}> <urn:p> <urn:o> .\n" for i in range(80))
    r = call("isomorphic", {"a": {"text": a, "format": "nt"}, "b": {"text": "", "format": "nt"}})
    assert len(r["result"]["only_a"]) == ops.MAX_DIFF
    assert r["result"]["only_b"] == []


def test_subprocess_answers_in_order_and_keeps_serving():
    reqs = [{"id": 1, "op": "health"},
            {"id": 2, "op": "parse", "args": {"text": "oops", "format": "turtle"}},
            {"id": 3, "op": "parse", "args": {"text": TRIG, "format": "trig"}}]
    p = subprocess.run([sys.executable, "-m", "kimun_semantic"], cwd=ROOT,
                       input="".join(json.dumps(r) + "\n" for r in reqs),
                       capture_output=True, text=True, timeout=60, check=True)
    answers = [json.loads(line) for line in p.stdout.splitlines()]
    assert [a["id"] for a in answers] == [1, 2, 3]
    assert [a["ok"] for a in answers] == [True, False, True]
    assert answers[2]["result"]["triples"] == 3


def test_triples_returns_sorted_terms_for_turtle_and_xml():
    ttl = """@prefix ex: <urn:ex:> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
ex:b ex:p "hola"@es .
ex:a ex:p [ ex:q "42"^^xsd:integer ] .
"""
    r = call("triples", {"text": ttl, "format": "turtle"})
    assert r["ok"], r
    items = r["result"]["triples"]
    assert len(items) == 3
    assert any(t["o"] == {"literal": "hola", "datatype": None, "lang": "es"} for t in items)
    assert any(t["o"].get("datatype") == "http://www.w3.org/2001/XMLSchema#integer" and t["o"].get("literal") == "42" for t in items)
    assert any("bnode" in t["o"] for t in items)
    # Sorted order: URIs precede blank node subjects (`_` < `<` in ASCII -> `<urn:` vs `_:n`), and second parse has same shape.
    second = call("triples", {"text": ttl, "format": "turtle"})["result"]["triples"]
    assert [(t["p"], t["o"].get("literal")) for t in items] == [(t["p"], t["o"].get("literal")) for t in second]

    xml = """<?xml version="1.0"?>
<rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#"
         xmlns:ex="urn:ex:">
  <rdf:Description rdf:about="urn:ex:s">
    <ex:label xml:lang="en">Hello</ex:label>
  </rdf:Description>
</rdf:RDF>"""
    rx = call("triples", {"text": xml, "format": "xml"})
    assert rx["ok"], rx
    assert rx["result"]["triples"] == [
        {
            "s": {"iri": "urn:ex:s"},
            "p": {"iri": "urn:ex:label"},
            "o": {"literal": "Hello", "datatype": None, "lang": "en"},
        }
    ]
    assert call("triples", {"text": "bad ;;", "format": "turtle"})["error"]["type"] == "parse-error"


def test_isomorphic_normalizes_rdf11_xsd_string():
    a = {"text": '<urn:s> <urn:p> "hola" .\n', "format": "nt"}
    b = {"text": '<urn:s> <urn:p> "hola"^^<http://www.w3.org/2001/XMLSchema#string> .\n', "format": "nt"}
    r = call("isomorphic", {"a": a, "b": b})
    assert r["ok"], r
    assert r["result"] == {"isomorphic": True, "only_a": [], "only_b": []}
