"""`kimun.declare`: the `declare` group over the real command line."""

from __future__ import annotations

import json

import pytest

from kimun import KimunError, declare

READ = {"ok": True, "command": "declare read",
        "data": {"root": "PROJ", "files": [], "summary": {"files": 1, "propositions": 2}}}


def test_read_asks_for_the_project_readings(answers, kimun_bin, tmp_path):
    log = answers({"declare read": READ})
    data = declare.read(str(tmp_path))
    assert data["summary"]["propositions"] == 2
    assert json.loads(log.read_text().splitlines()[0]) == ["--format", "json", "declare", "read"]


def test_read_can_skip_the_readings(answers, kimun_bin, tmp_path):
    log = answers({"declare read": READ})
    declare.read(str(tmp_path), declared_only=True)
    assert "--declared-only" in json.loads(log.read_text().splitlines()[0])


def test_add_sends_the_form_and_the_target_file(answers, kimun_bin, tmp_path):
    log = answers({"declare add": {"ok": True, "command": "declare add", "data": {}}})
    declare.add("(isa a b)", to="kimun/app.clj", project=str(tmp_path))
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "declare", "add", "--to", "kimun/app.clj", "(isa a b)"]


def test_remove_sends_the_form_and_the_target_file(answers, kimun_bin, tmp_path):
    log = answers({"declare remove": {"ok": True, "command": "declare remove",
                                     "data": {"removed": True, "propositions": []}}})
    data = declare.remove("(isa a b)", to="kimun/app.clj", project=str(tmp_path))
    assert data["removed"] is True
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "declare", "remove", "--to", "kimun/app.clj",
                    "(isa a b)"]


def test_remove_propagates_the_declare_usage_error(answers, kimun_bin, tmp_path):
    answers({"declare remove": {"ok": False, "error": {"type": "cli/usage",
                                                       "message": "declare remove needs --to"},
                                 "exit": 6}})
    with pytest.raises(KimunError) as caught:
        declare.remove("(isa a b)", project=str(tmp_path))
    assert caught.value.exit == 6
    assert caught.value.type == "cli/usage"


def test_assert_and_retract_send_the_persisting_sdk_forms(answers, kimun_bin, tmp_path):
    log = answers({"eval": {"ok": True, "command": "eval",
                             "data": {"value": {"persisted": True, "id": "abc"}}}})
    data = declare.assert_({"r": "explica", "a": "guia.intro", "b": "demo.core"},
                           project=str(tmp_path), by="jp", reason="reviewed")
    assert data["value"]["persisted"] is True
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv[:3] == ["--format", "json", "eval"]
    assert argv[3] == "--"
    assert argv[4] == ('(assert! {:r "explica" :a {:term "guia.intro"} '
                       ':b {:term "demo.core"}} {:by "jp" :reason "reviewed"})')
    declare.retract("prop:abc", project=str(tmp_path), reason="withdrawn")
    argv = json.loads(log.read_text().splitlines()[1])
    assert argv[4] == '(retract! "prop:abc" {:reason "withdrawn"})'


def test_anchors_terms_about_and_members_name_their_subcommand(answers, kimun_bin, tmp_path):
    log = answers({"declare anchors": {"ok": True, "data": {}},
                   "declare terms": {"ok": True, "data": {}},
                   "declare about": {"ok": True, "data": {}},
                   "declare members": {"ok": True, "data": {}}})
    root = str(tmp_path)
    declare.anchors(root, files=["kimun/app.clj"])
    declare.terms(root)
    declare.about("UI.view", root, exact=True)
    declare.members("TaskDoc", root)
    rows = [json.loads(line) for line in log.read_text().splitlines()]
    commands = [row[2:] for row in rows]
    assert commands[0] == ["declare", "anchors", "kimun/app.clj"]
    assert commands[1] == ["declare", "terms"]
    assert commands[2] == ["declare", "about", "UI.view", "--exact"]
    assert commands[3] == ["declare", "members", "TaskDoc"]


def test_generate_check_exits_three_when_a_file_differs(answers, kimun_bin, tmp_path):
    answers({"declare generate": {"ok": False,
                                 "error": {"type": "declare/outdated",
                                           "message": "1 generated file differs",
                                           "data": {"paths": ["docs/x.md"]}},
                                 "exit": 3}})
    with pytest.raises(KimunError) as caught:
        declare.generate(str(tmp_path), check=True)
    assert caught.value.exit == 3
    assert caught.value.data["paths"] == ["docs/x.md"]


def test_generate_check_is_a_flag_on_the_same_subcommand(answers, kimun_bin, tmp_path):
    log = answers({"declare generate": {"ok": True, "data": {"written": []}}})
    declare.generate(str(tmp_path), check=True, paths=["docs/x.md"])
    assert json.loads(log.read_text().splitlines()[0])[2:] == [
        "declare", "generate", "--check", "docs/x.md"]
