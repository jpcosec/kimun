"""Tests for the owlrl ``reason`` and pySHACL ``validate`` operations."""

import pytest

from kimun_semantic import ops

DOMAIN = """\
@prefix ex: <http://example.org/> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .

<urn:kimun:context:demo> {
  ex:writes rdfs:domain ex:Author .
  ex:ana ex:writes ex:book .
  ex:Author rdfs:subClassOf ex:Person .
}
"""


def test_reason_domain_and_subclass_without_axioms():
    for profile in ("owlrl", "rdfs"):
        r = ops.reason_op({"text": DOMAIN, "format": "trig", "profile": profile})
        assert r["engine"].startswith("owlrl ")
        lines = r["inferred"].splitlines()
        assert "<http://example.org/ana> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://example.org/Author> ." in lines
        assert "<http://example.org/ana> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> <http://example.org/Person> ." in lines
        assert lines == sorted(lines)
        assert not any(l.startswith("<http://www.w3.org/") for l in lines), lines
        assert not any("_:" in l for l in lines)


def test_reason_rejects_bad_profile():
    with pytest.raises(ops.OpError) as e:
        ops.reason_op({"text": DOMAIN, "format": "trig", "profile": "dl"})
    assert e.value.kind == "bad-request"


SHAPES = """\
@prefix ex: <http://example.org/> .
@prefix sh: <http://www.w3.org/ns/shacl#> .

ex:TaskShape a sh:NodeShape ;
  sh:targetClass ex:Task ;
  sh:property [ sh:path ex:text ; sh:minCount 1 ; sh:minLength 3 ] .
"""


def test_validate_conforms_and_violation():
    good = "@prefix ex: <http://example.org/> .\nex:t1 a ex:Task ; ex:text \"hello\" .\n"
    bad = "@prefix ex: <http://example.org/> .\nex:t2 a ex:Task ; ex:text \"hi\" .\nex:t3 a ex:Task .\n"
    shapes = {"text": SHAPES, "format": "turtle"}
    ok = ops.validate_op({"data": {"text": good, "format": "turtle"}, "shapes": shapes})
    assert ok["conforms"] is True and ok["results"] == []
    assert ok["engine"].startswith("pyshacl ")
    no = ops.validate_op({"data": {"text": bad, "format": "turtle"}, "shapes": shapes})
    assert no["conforms"] is False
    comps = sorted(r["constraint_component"] for r in no["results"])
    assert comps == ["<http://www.w3.org/ns/shacl#MinCountConstraintComponent>",
                     "<http://www.w3.org/ns/shacl#MinLengthConstraintComponent>"]
    assert {r["focus"] for r in no["results"]} == {"<http://example.org/t2>", "<http://example.org/t3>"}
    assert all(r["severity"] == "<http://www.w3.org/ns/shacl#Violation>" for r in no["results"])
    assert all(r["source_shape"] for r in no["results"])
