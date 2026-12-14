"""`kimun.models`: `extract`, `render` and `validate` build the command and hand back its data.

The three are the *stable* part of the surface (`docs/v2/18` §1), so the argv each builds is
pinned here: a model is always named, and the payload/document flag is the one the CLI takes
(`extract MODEL --input DOC`, `render MODEL --data PAYLOAD`, `validate MODEL --input|--data`).
"""

from __future__ import annotations

import json

from kimun import models


def test_extract_names_the_model_and_sends_the_document(answers, kimun_bin, tmp_path):
    log = answers({"extract": {"ok": True, "data": {"model": "NoteDoc", "payload": {}}}})
    models.extract("docs/x.md", "Note.edn", project=str(tmp_path))
    assert json.loads(log.read_text().splitlines()[0])[2:] == [
        "extract", "Note.edn", "--input", "docs/x.md"]


def test_extract_needs_a_model(answers, kimun_bin, tmp_path):
    answers({"extract": {"ok": True, "data": {}}})
    try:
        models.extract("docs/x.md", project=str(tmp_path))
    except TypeError as error:  # the wrapper asks for it rather than building a broken argv
        assert "model" in str(error)
    else:  # pragma: no cover - a keyword-only model would change the signature
        raise AssertionError("extract accepted a document without a model")


def test_render_names_the_model_and_sends_the_payload(answers, kimun_bin, tmp_path):
    log = answers({"render": {"ok": True, "data": "# T\n"}})
    data = models.render("p.json", "Note.edn", project=str(tmp_path))
    assert data is not None
    assert json.loads(log.read_text().splitlines()[0])[2:] == [
        "render", "Note.edn", "--data", "p.json"]


def test_render_without_a_model_is_allowed_by_the_cli(answers, kimun_bin, tmp_path):
    log = answers({"render": {"ok": True, "data": "# T\n"}})
    models.render("p.json", project=str(tmp_path))
    assert json.loads(log.read_text().splitlines()[0])[2:] == ["render", "--data", "p.json"]


def test_validate_defaults_to_render_validity(answers, kimun_bin, tmp_path):
    log = answers({"validate": {"ok": True, "data": {"ok": True}}})
    models.validate(document="docs/x.md", project=str(tmp_path))
    assert "--mode" not in json.loads(log.read_text().splitlines()[0])
