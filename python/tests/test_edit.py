"""`kimun.edit`: exact replacements over the real command line (argv shape)."""

from __future__ import annotations

import json

from kimun import edit

ANSWER = {"ok": True, "command": "edit",
          "data": {"path": "guide.md", "written": True, "matchers": ["exact"],
                   "replacements": 1, "activity": {"id": "a1", "op": "edit-file!"}}}


def test_edit_file_renders_edits_as_edn_and_sends_the_hash(answers, kimun_bin, tmp_path):
    log = answers({"edit": ANSWER})
    data = edit.edit_file("guide.md", [{"old": "alpha", "new": "ALPHA"}], "abc123",
                          project=str(tmp_path), actor="alice", group="k3")
    assert data["activity"]["id"] == "a1"
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "edit", "guide.md",
                    "--edits", '[{:old "alpha" :new "ALPHA"}]',
                    "--expected-hash", "abc123",
                    "--actor", "alice", "--group", "k3"]


def test_edit_file_replace_all_and_edn_passthrough(answers, kimun_bin, tmp_path):
    log = answers({"edit": ANSWER})
    edit.edit_file("guide.md", [{"old": "x", "new": "y", "replace_all": True}], "h",
                   project=str(tmp_path))
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv[5] == '[{:old "x" :new "y" :replace-all? true}]'

    edit.edit_file("guide.md", "[{:old \"a\" :new \"b\"}]", "h", project=str(tmp_path))
    argv = json.loads(log.read_text().splitlines()[1])
    assert argv[5] == '[{:old "a" :new "b"}]'
