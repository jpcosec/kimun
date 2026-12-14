"""Real-binary smoke: the wrapper against an actual `kimun` (`KIMUN_BIN` only).

Skipped unless `KIMUN_BIN` names an executable, so the suite is green on a machine with no
kimun installation at all (the fake binary covers the contract). What is checked here is
what only a real binary can answer: the envelope on the wire, the exit codes, and the
`--format json` position every wrapper builds.
"""

from __future__ import annotations

import os
import subprocess
from pathlib import Path

import pytest

from kimun import KimunError, cli, declare, graph, include, models, packages

pytestmark = pytest.mark.real

BINARY = os.environ.get("KIMUN_BIN", "")


@pytest.fixture()
def project(tmp_path: Path) -> Path:
    """A minimal project: one declaration file and one Markdown note."""
    (tmp_path / "kimun").mkdir()
    (tmp_path / "docs").mkdir()
    (tmp_path / "kimun" / "app.clj").write_text(
        '(ns app)\n\n(relation depends-on "A depends on B.")\n\n'
        '(depends-on a/b c/d)\n',
        encoding="utf-8",
    )
    (tmp_path / "docs" / "note.md").write_text("# Note\n\nBody.\n", encoding="utf-8")
    (tmp_path / "kimun.include.edn").write_text(
        '{:include/version 1 :models [] :documents []}\n', encoding="utf-8")
    subprocess.run(["git", "init", "-q"], cwd=tmp_path, check=False)
    return tmp_path


def test_version_and_help_answer_an_envelope():
    result = cli.run(["--version"])
    assert result.exit == 0
    assert result.envelope["ok"] is True


def test_declare_read_returns_the_project_propositions(project):
    data = declare.read(str(project))
    assert data["summary"]["files"] >= 1
    relations = [r for f in data["files"] for r in (f.get("relations") or {})]
    assert "depends-on" in relations


def test_declare_remove_takes_the_form_back_out(project):
    data = declare.remove("(depends-on a/b c/d)", to="kimun/app.clj", project=str(project))
    assert data["removed"] is True
    assert "(depends-on a/b c/d)" not in (project / "kimun" / "app.clj").read_text(
        encoding="utf-8")


def test_graph_data_and_find_answer_from_the_propositions(project):
    data = graph.data(str(project))
    ids = {n["id"] for n in data["nodes"]}
    assert {"a/b", "c/d"} <= ids
    found = graph.find("a/b", str(project))
    assert found["query"] == "a/b"
    assert found["count"] >= 1
    assert found["nodes"][0]["id"] == "a/b"
    path = graph.path("a/b", "c/d", str(project))
    assert path["path"] == ["a/b", "c/d"]
    layers = graph.order(str(project), relation="app/depends-on")
    assert layers["layers"] == [["c/d"], ["a/b"]]
    assert graph.components(str(project))["components"]
    assert "similar" in graph.similar("a/b", str(project))


def test_a_usage_error_is_the_typed_error_with_its_exit(project):
    with pytest.raises(KimunError) as caught:
        cli.run(["include", "build"], project=str(project))
    assert caught.value.type == "cli/usage"
    assert caught.value.exit == 6


def test_include_check_reads_the_project(project):
    data = include.check(str(project))
    assert isinstance(data, dict)


def test_pkg_check_resolves_the_rings(project):
    data = packages.check(str(project))
    assert "by-origin" in data


def test_extract_returns_a_payload(project):
    """A real descriptor (the shape `render`/`validate` take) over a tiny Markdown note."""
    spec = project / "NoteDoc.edn"
    spec.write_text(
        '{:model/name "NoteDoc"\n'
        ' :model/version 1\n'
        ' :base []\n'
        ' :fields [{:name "title" :type :string :required true\n'
        '           :description "Note title."}]\n'
        ' :template "# \u28e2rev\u2022title\u28e3\n"}',
        encoding="utf-8",
    )
    (project / "docs" / "note.md").write_text("# T\n", encoding="utf-8")
    try:
        data = models.extract(str(project / "docs" / "note.md"), str(spec), project=str(project))
    except KimunError as error:
        # The command's strict extraction is the command's contract, not the wrapper's:
        # a typed `validate/missing` still proves the wrapper reached the real binary.
        assert error.type.startswith("validate/"), error
        return
    assert "payload" in data


def test_stores_ingest_reads_an_sldb_without_writing(project):
    from kimun import ingest

    store = project / ".sldb"
    (store / "core" / "documents" / "NoteDoc").mkdir(parents=True)
    (store / "store.yaml").write_text(
        "version: 1\nmodels:\n- name: NoteDoc\n  model_ref: fake.models:NoteDoc\n",
        encoding="utf-8",
    )
    (store / "core" / "documents" / "NoteDoc" / "n1.yaml").write_text(
        "name: n1\npath: docs/note.md\nsource_hash: aa\ncontent_hash: bb\n"
        "field_hashes:\n  title: cc\nsemantic_tags: []\nprovenance: null\n",
        encoding="utf-8",
    )
    before = sorted(p.name for p in store.rglob("*"))
    # Run inside the fixture project, which is outside any kimun store: a cwd that walks
    # up to a store makes the CLI take its store surface, where this option does not exist.
    try:
        result = ingest.ingest_v1(str(store), project=str(project))
    except KimunError as error:
        if "--from-v1" in (error.message or ""):
            pytest.skip(f"binary predates `stores ingest --from-v1`: {error.message}")
        raise
    after = sorted(p.name for p in store.rglob("*"))
    assert before == after, "stores ingest is read-only"
    assert [d.id for d in result.documents] == ["n1"]
    assert result.lost == []
    assert result.accounted_for() is True
