"""`kimun.history`: provenance list/show/revert over the real command line."""

from __future__ import annotations

import json

from kimun import history

LIST = {"ok": True, "command": "history list",
        "data": {"root": "PROJ", "count": 1,
                 "activities": [{"id": "a1", "actor": "alice", "op": "write-file!"}]}}


def test_list_passes_the_filters(answers, kimun_bin, tmp_path):
    log = answers({"history list": LIST})
    data = history.list(str(tmp_path), group="import", actor="alice", path="docs/a.md")
    assert data["activities"][0]["id"] == "a1"
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "history", "list",
                    "--group", "import", "--actor", "alice", "--path", "docs/a.md"]


def test_show_sends_the_id(answers, kimun_bin, tmp_path):
    log = answers({"history show": {"ok": True, "command": "history show",
                                     "data": {"activity": {"id": "a1"}}}})
    data = history.show("a1", project=str(tmp_path))
    assert data["activity"]["id"] == "a1"
    assert json.loads(log.read_text().splitlines()[0]) == [
        "--format", "json", "history", "show", "a1"]


def test_revert_by_id_sends_actor_and_reason(answers, kimun_bin, tmp_path):
    log = answers({"history revert": {"ok": True, "command": "history revert",
                                       "data": {"status": "reverted", "reverted": ["a1"]}}})
    data = history.revert("a1", project=str(tmp_path), actor="bob", reason="undo")
    assert data["reverted"] == ["a1"]
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "history", "revert", "a1",
                    "--actor", "bob", "--reason", "undo"]


def test_revert_by_group(answers, kimun_bin, tmp_path):
    log = answers({"history revert": {"ok": True, "command": "history revert",
                                       "data": {"status": "reverted", "reverted": ["a2", "a1"]}}})
    history.revert(project=str(tmp_path), group="import")
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "history", "revert", "--group", "import"]
