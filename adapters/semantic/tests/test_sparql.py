"""Tests for the pyoxigraph SPARQL operation in kimun_semantic.ops."""

import hashlib

import pytest

from kimun_semantic import ops

TRIG = """\
@prefix ex: <http://example.org/> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .

<urn:kimun:context:demo> {
  ex:Alice ex:knows ex:Bob ;
           ex:label "Alicia"@es ;
           ex:age "30"^^xsd:integer .
  ex:Bob ex:label "Roberto" .
}
"""


def test_select_ask_construct_describe():
    data = {"text": TRIG, "format": "trig"}

    sel = ops.sparql_op({
        "data": data,
        "query": "PREFIX ex: <http://example.org/> SELECT ?a ?b WHERE { ?a ex:knows ?b }",
    })
    assert sel["form"] == "select"
    assert sel["engine"].startswith("pyoxigraph ")
    assert sel["vars"] == ["a", "b"]
    assert sel["rows"] == [{"a": {"iri": "http://example.org/Alice"}, "b": {"iri": "http://example.org/Bob"}}]

    ask_t = ops.sparql_op({"data": data, "query": "PREFIX ex: <http://example.org/> ASK { ex:Alice ex:knows ex:Bob }"})
    assert ask_t["form"] == "ask" and ask_t["boolean"] is True

    ask_f = ops.sparql_op({"data": data, "query": "PREFIX ex: <http://example.org/> ASK { ex:Bob ex:knows ex:Alice }"})
    assert ask_f["boolean"] is False

    con = ops.sparql_op({
        "data": data,
        "query": "PREFIX ex: <http://example.org/> CONSTRUCT { ?b ex:knownBy ?a } WHERE { ?a ex:knows ?b }",
    })
    assert con["form"] == "construct"
    assert "<http://example.org/Bob> <http://example.org/knownBy> <http://example.org/Alice> ." in con["triples"]

    desc = ops.sparql_op({"data": data, "query": "PREFIX ex: <http://example.org/> DESCRIBE ex:Bob"})
    assert desc["form"] == "describe"
    assert "<http://example.org/Bob>" in desc["triples"]


def test_literal_types_and_lang():
    data = {"text": TRIG, "format": "trig"}
    res = ops.sparql_op({
        "data": data,
        "query": "PREFIX ex: <http://example.org/> SELECT ?l ?age ?plain WHERE { ex:Alice ex:label ?l ; ex:age ?age . ex:Bob ex:label ?plain }",
    })
    row = res["rows"][0]
    assert row["l"] == {"literal": "Alicia", "datatype": None, "lang": "es"}
    assert row["age"] == {"literal": "30", "datatype": "http://www.w3.org/2001/XMLSchema#integer", "lang": None}
    assert row["plain"] == {"literal": "Roberto", "datatype": None, "lang": None}


def test_update_rejected_and_syntax_error():
    data = {"text": TRIG, "format": "trig"}
    for upd in [
        "INSERT DATA { <http://a> <http://p> <http://b> }",
        "# comment\nPREFIX ex: <http://example.org/>\nDELETE WHERE { ?s ?p ?o }",
        "CLEAR ALL",
    ]:
        with pytest.raises(ops.OpError) as exc:
            ops.sparql_op({"data": data, "query": upd})
        assert exc.value.kind == "read-only"

    with pytest.raises(ops.OpError) as exc:
        ops.sparql_op({"data": data, "query": "SELECT ?x WHERE {"})
    assert exc.value.kind == "query-error"


def test_store_sha256_cache():
    data = {"text": TRIG, "format": "trig"}
    ops.sparql_op({"data": data, "query": "ASK { ?s ?p ?o }"})
    store1 = ops._SPARQL_CACHE["store"]
    ops.sparql_op({"data": data, "query": "SELECT ?s WHERE { ?s ?p ?o } LIMIT 1"})
    assert ops._SPARQL_CACHE["store"] is store1


def test_sparql_by_sha256_uses_the_loaded_text_or_asks_for_it():
    ask = "ASK { ?s ?p ?o }"
    ops._SPARQL_CACHE.update(key=None, store=None)
    by_sha = {"sha256": hashlib.sha256(TRIG.encode("utf-8")).hexdigest(), "format": "trig"}
    with pytest.raises(ops.OpError) as exc:
        ops.sparql_op({"data": by_sha, "query": ask})
    assert exc.value.kind == "unknown-data"
    ops.sparql_op({"data": {"text": TRIG, "format": "trig"}, "query": ask})
    assert ops.sparql_op({"data": by_sha, "query": ask})["boolean"] is True
    for other in [{"sha256": "0" * 64, "format": "trig"}, dict(by_sha, format="turtle")]:
        with pytest.raises(ops.OpError) as exc:
            ops.sparql_op({"data": other, "query": ask})
        assert exc.value.kind == "unknown-data"
