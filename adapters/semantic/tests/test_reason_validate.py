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


CASES = """\
@prefix ex: <http://example.org/> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix owl: <http://www.w3.org/2002/07/owl#> .

<urn:kimun:context:demo> {
  ex:Ayudante rdfs:subClassOf ex:Agent .
  ex:Agent rdfs:subClassOf ex:Ente .
  ex:x a ex:Ayudante .
  ex:uses rdfs:domain ex:Agent .
  ex:x ex:uses ex:y .
  ex:parte-de owl:inverseOf ex:contiene .
  ex:a ex:parte-de ex:b .
  ex:A owl:equivalentClass ex:B .
}
"""

EX = "http://example.org/"
RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type"
RDFS_SUBCLASS = "http://www.w3.org/2000/01/rdf-schema#subClassOf"
RDFS_DOMAIN = "http://www.w3.org/2000/01/rdf-schema#domain"
OWL_INVERSE_OF = "http://www.w3.org/2002/07/owl#inverseOf"


def _find_expl(r, s, p, o):
    """The explanation of the inferred triple of full IRIs `s p o`, or None."""
    want = ({"iri": s}, {"iri": p}, {"iri": o})
    for e in r["explanations"]:
        if (e["s"], e["p"], e["o"]) == want:
            return e
    return None


def _premises(e):
    return {(p["s"]["iri"], p["p"]["iri"], p["o"]["iri"]) for p in e["premises"]}


def test_reason_explains_subclass_domain_inverse():
    r = ops.reason_op({"text": CASES, "format": "trig", "profile": "owlrl"})
    sub = _find_expl(r, EX + "x", RDF_TYPE, EX + "Agent")
    assert sub["rule"] == "cax-sco"
    assert _premises(sub) == {(EX + "Ayudante", RDFS_SUBCLASS, EX + "Agent"),
                              (EX + "x", RDF_TYPE, EX + "Ayudante")}
    inv = _find_expl(r, EX + "b", EX + "contiene", EX + "a")
    assert inv["rule"] == "prp-inv1"
    assert _premises(inv) == {(EX + "parte-de", OWL_INVERSE_OF, EX + "contiene"),
                               (EX + "a", EX + "parte-de", EX + "b")}


def test_reason_explains_domain():
    text = (CASES.replace("  ex:Ayudante rdfs:subClassOf ex:Agent .\n", "")
                  .replace("  ex:Agent rdfs:subClassOf ex:Ente .\n", "")
                  .replace("  ex:x a ex:Ayudante .\n", ""))
    for profile, rule in (("owlrl", "prp-dom"), ("rdfs", "rdfs2")):
        r = ops.reason_op({"text": text, "format": "trig", "profile": profile})
        dom = _find_expl(r, EX + "x", RDF_TYPE, EX + "Agent")
        assert dom is not None and dom["rule"] == rule, profile
        assert _premises(dom) == {(EX + "uses", RDFS_DOMAIN, EX + "Agent"),
                                  (EX + "x", EX + "uses", EX + "y")}


def test_reason_explains_subclass_chain_without_circles():
    for profile in ("owlrl", "rdfs"):
        r = ops.reason_op({"text": CASES, "format": "trig", "profile": profile})
        first = _find_expl(r, EX + "x", RDF_TYPE, EX + "Agent")
        second = _find_expl(r, EX + "x", RDF_TYPE, EX + "Ente")
        # (x type Agent) has two derivations (subclass and domain); the first rule in
        # table order wins. The chain step is always the subclass rule.
        assert first["rule"] in (("cax-sco", "prp-dom") if profile == "owlrl" else ("rdfs9", "rdfs2"))
        assert second["rule"] == ("cax-sco" if profile == "owlrl" else "rdfs9")
        # the chain step uses the deduced (x type Agent); both end in input triples
        assert (EX + "x", RDF_TYPE, EX + "Agent") in _premises(second)
        assert (EX + "Agent", RDFS_SUBCLASS, EX + "Ente") in _premises(second)
        if first["rule"] in ("cax-sco", "rdfs9"):
            assert _premises(first) == {(EX + "Ayudante", RDFS_SUBCLASS, EX + "Agent"),
                                        (EX + "x", RDF_TYPE, EX + "Ayudante")}
        else:
            assert _premises(first) == {(EX + "uses", RDFS_DOMAIN, EX + "Agent"),
                                        (EX + "x", EX + "uses", EX + "y")}


def test_reason_rdfs_profile_names_rdfs_rules_and_skips_inverse():
    r = ops.reason_op({"text": CASES, "format": "trig", "profile": "rdfs"})
    assert _find_expl(r, EX + "x", RDF_TYPE, EX + "Ente")["rule"] == "rdfs9"
    # the rdfs profile does not deduce owl:inverseOf consequences at all
    assert _find_expl(r, EX + "b", EX + "contiene", EX + "a") is None
    assert f"<{EX}b> <{EX}contiene> <{EX}a> ." not in r["inferred"].splitlines()


def test_reason_uncovered_rule_deduces_without_explanation():
    r = ops.reason_op({"text": CASES, "format": "trig", "profile": "owlrl"})
    # scm-dom1 is not covered: (uses domain Ente) follows from (uses domain Agent)
    # and (Agent subClassOf Ente), but carries no explanation
    line = f"<{EX}uses> <{RDFS_DOMAIN}> <{EX}Ente> ."
    assert line in r["inferred"].splitlines()
    assert _find_expl(r, EX + "uses", RDFS_DOMAIN, EX + "Ente") is None
    # every explanation is of a triple that is in the inferred set
    inferred = set(r["inferred"].splitlines())
    for e in r["explanations"]:
        s, p, o = e["s"]["iri"], e["p"]["iri"], e["o"]["iri"]
        assert f"<{s}> <{p}> <{o}> ." in inferred


def test_reason_explains_a_deduction_whose_literal_is_answered_normalized():
    text = """@prefix ex: <http://example.org/> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
ex:p rdfs:subPropertyOf ex:q .
ex:x ex:p "01"^^xsd:integer .
"""
    r = ops.reason_op({"text": text, "format": "turtle", "profile": "owlrl"})
    [e] = [e for e in r["explanations"] if e["p"] == {"iri": EX + "q"} and e["s"] == {"iri": EX + "x"}]
    assert e["rule"] == "prp-spo1"
    assert len(e["premises"]) == 2


def test_reason_deduced_set_unchanged_by_explanations():
    for profile in ("owlrl", "rdfs"):
        r = ops.reason_op({"text": CASES, "format": "trig", "profile": profile})
        lines = r["inferred"].splitlines()
        assert lines == sorted(lines)
        assert len(lines) == len(set(lines))
        assert not any("_:" in l for l in lines)
        assert not any(l.startswith("<http://www.w3.org/") for l in lines)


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


PIECES = """\
@prefix ex: <http://example.org/> .
@prefix owl: <http://www.w3.org/2002/07/owl#> .

ex:piece-backend a ex:Piece ; ex:depends-on ex:piece-legacy .
ex:piece-legacy owl:deprecated true .
"""

PIECE_SHAPES = """\
@prefix ex: <http://example.org/> .
@prefix owl: <http://www.w3.org/2002/07/owl#> .
@prefix sh: <http://www.w3.org/ns/shacl#> .

ex:PieceNotDeprecated a sh:NodeShape ;
  sh:not [ sh:property [ sh:path owl:deprecated ; sh:hasValue true ] ] .
ex:NoDependencyOnADeprecatedPiece a sh:NodeShape ;
  sh:targetClass ex:Piece ;
  sh:property [ sh:path ex:depends-on ; %s ] .
"""


@pytest.mark.parametrize("constraint, component", [
    ("sh:node ex:PieceNotDeprecated", "Node"),
    ("sh:or ( ex:PieceNotDeprecated )", "Or"),
    ("sh:and ( ex:PieceNotDeprecated )", "And"),
    ("sh:not [ sh:property [ sh:path owl:deprecated ; sh:hasValue true ] ]", "Not"),
])
def test_validate_reports_a_nested_shape_only_through_the_outer_one(constraint, component):
    """SHACL Core 4.7.1: validating the nested shape adds no result of its own."""
    r = ops.validate_op({"data": {"text": PIECES, "format": "turtle"},
                         "shapes": {"text": PIECE_SHAPES % constraint, "format": "turtle"}})
    assert r["conforms"] is False
    assert [(x["focus"], x["path"], x["value"], x["source_shape"], x["constraint_component"])
            for x in r["results"]] == [
        ("<http://example.org/piece-backend>", "<http://example.org/depends-on>",
         "<http://example.org/piece-legacy>", "<http://example.org/NoDependencyOnADeprecatedPiece>",
         f"<http://www.w3.org/ns/shacl#{component}ConstraintComponent>")]
