"""`kimun.include.plan` and `kimun.packages.{locked,mount}`, `models.validate`,
`declare.preview`: the §6 names that had no test.

Each one is checked against the argv it builds and the answer it parses, with the fake binary
answering the shapes the real commands produce (probed on 2026-12-13, see `kimun/include.py`).
"""

from __future__ import annotations

import json

import pytest

from kimun import declare, include, models, packages

CHECK = {"ok": True, "command": "include check",
         "data": {"ok": True, "staged?": False,
                  "findings": {"declared-missing": 2, "declared-not-tracked": 1,
                               "store-tracked": 0, "store-undeclared": 0,
                               "declared-not-in-store": 0, "tracked-undeclared": 0}}}


def test_include_check_asks_for_the_command(answers, kimun_bin, tmp_path):
    log = answers({"include check": CHECK})
    data = include.check(str(tmp_path))
    assert data["findings"]["declared-missing"] == 2
    assert json.loads(log.read_text().splitlines()[0])[2:] == ["include", "check"]


def test_include_check_staged_flag(answers, kimun_bin, tmp_path):
    log = answers({"include check": CHECK})
    include.check(str(tmp_path), staged=True)
    assert "--staged" in json.loads(log.read_text().splitlines()[0])


def test_plan_reports_the_counts_the_command_answers(answers, kimun_bin, tmp_path):
    answers({"include check": CHECK})
    answer = include.plan(["kimun/app.clj", "docs/x.md"], str(tmp_path))
    assert answer["asked"] == ["kimun/app.clj", "docs/x.md"]
    assert answer["ok"] is True and answer["staged"] is False
    assert answer["counts"]["declared-missing"] == 2
    assert answer["drift"] == 3, "the sum of the non-zero buckets"
    assert "flags" not in answer, "the command does not say which path drifts"


def test_plan_survives_an_answer_without_findings(answers, kimun_bin, tmp_path):
    answers({"include check": {"ok": True, "data": {"ok": True}}})
    answer = include.plan([], str(tmp_path))
    assert answer["counts"] == {} and answer["drift"] == 0


PKGS = {"ok": True, "command": "pkg list",
        "data": {"packages": [{"id": "graphui/onto", "ring": 1, "origin": "locked",
                               "manifest-path": "/p/onto/pkg.edn"},
                              {"id": "vocab/rdf", "ring": 1, "origin": "bundled"}]}}


def test_list_packages_reads_ids_rings_and_origins(answers, kimun_bin, tmp_path):
    log = answers({"pkg list": PKGS})
    rows = packages.list(str(tmp_path))
    assert [(p.id, p.ring, p.origin) for p in rows] == [
        ("graphui/onto", 1, "locked"), ("vocab/rdf", 1, "bundled")]
    assert json.loads(log.read_text().splitlines()[0])[2:] == ["pkg", "list"]


def test_locked_keeps_only_the_pinned_packages(answers, kimun_bin, tmp_path):
    answers({"pkg list": PKGS})
    locked = packages.locked(str(tmp_path))
    assert [p.id for p in locked] == ["graphui/onto"]


def test_mount_checks_the_project_that_owns_the_lock(answers, kimun_bin, tmp_path):
    log = answers({"pkg list": PKGS,
                   "pkg check": {"ok": True, "data": {"by-origin": {"locked": 1}}}})
    lock = tmp_path / "kimun.lock.edn"
    lock.write_text("[{:id graphui/onto :path \"packages/graphui/onto\"}]\n", encoding="utf-8")
    data = packages.mount(str(lock))
    assert data["by-origin"]["locked"] == 1
    argv = json.loads(log.read_text().splitlines()[-1])
    assert argv[2:] == ["pkg", "check"], "mount resolves the lock by checking its project"


def test_mount_without_a_lock_file_says_so(kimun_bin, tmp_path):
    with pytest.raises(FileNotFoundError, match="kimun.lock.edn"):
        packages.mount(str(tmp_path / "nope" / "kimun.lock.edn"))


def test_validate_sends_input_and_mode(answers, kimun_bin, tmp_path):
    log = answers({"validate": {"ok": True, "data": {"ok": True}}})
    models.validate(document="docs/x.md", model="X.edn", mode="strict-roundtrip",
                    project=str(tmp_path))
    argv = json.loads(log.read_text().splitlines()[0])[2:]
    assert argv == ["validate", "X.edn", "--input", "docs/x.md", "--mode", "strict-roundtrip"]


def test_validate_takes_a_payload_instead_of_a_document(answers, kimun_bin, tmp_path):
    log = answers({"validate": {"ok": True, "data": {}}})
    models.validate(payload="p.json", project=str(tmp_path))
    assert json.loads(log.read_text().splitlines()[0])[2:] == ["validate", "--data", "p.json"]


def test_validate_needs_exactly_one_input(kimun_bin, tmp_path):
    with pytest.raises(ValueError, match="exactly one"):
        models.validate(project=str(tmp_path))
    with pytest.raises(ValueError, match="exactly one"):
        models.validate(document="a.md", payload="b.json", project=str(tmp_path))


def test_preview_names_the_subcommand_and_its_paths(answers, kimun_bin, tmp_path):
    log = answers({"declare preview": {"ok": True, "data": {"preview": []}}})
    declare.preview(str(tmp_path), paths=["docs/a.md"])
    assert json.loads(log.read_text().splitlines()[0])[2:] == [
        "declare", "preview", "docs/a.md"]
