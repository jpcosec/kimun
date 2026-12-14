"""`kimun.cli`: binary resolution, argv building, envelope parsing, error mapping."""

from __future__ import annotations

import json
import os
from pathlib import Path

import pytest

from kimun import cli


def test_explicit_binary_wins_over_env_and_path(monkeypatch, fake_binary):
    monkeypatch.setenv(cli.BIN_ENV, "/nope/not-here")
    assert cli.resolve_binary(str(fake_binary)) == str(fake_binary)


def test_kimun_bin_env_is_used_when_no_argument(monkeypatch, fake_binary):
    monkeypatch.setenv(cli.BIN_ENV, str(fake_binary))
    assert cli.resolve_binary() == str(fake_binary)


def test_inside_a_checkout_the_checkouts_binary_beats_path(monkeypatch, tmp_path):
    """The wrapper you develop must talk to the code you develop, not a stale install."""
    checkout = tmp_path / "bin" / "kimun"
    checkout.parent.mkdir()
    checkout.write_text("#!/bin/sh\n", encoding="utf-8")
    checkout.chmod(0o755)
    elsewhere = tmp_path / "path" / "kimun"
    elsewhere.parent.mkdir()
    elsewhere.write_text("#!/bin/sh\n", encoding="utf-8")
    elsewhere.chmod(0o755)
    monkeypatch.delenv(cli.BIN_ENV, raising=False)
    monkeypatch.setattr(cli, "_DEV_BIN", checkout)
    monkeypatch.setattr(cli.shutil, "which", lambda name: str(elsewhere))
    assert cli.resolve_binary() == str(checkout)


def test_an_installed_package_takes_path(monkeypatch, tmp_path):
    """A real installation has no checkout next to it, so `PATH` is the deployment's answer."""
    deployed = tmp_path / "usr" / "bin" / "kimun"
    deployed.parent.mkdir(parents=True)
    deployed.write_text("#!/bin/sh\n", encoding="utf-8")
    deployed.chmod(0o755)
    monkeypatch.delenv(cli.BIN_ENV, raising=False)
    monkeypatch.setattr(cli, "_DEV_BIN", tmp_path / "no-checkout" / "bin" / "kimun")
    monkeypatch.setattr(cli.shutil, "which", lambda name: str(deployed))
    assert cli.resolve_binary() == str(deployed)


def test_the_argument_still_wins_inside_a_checkout(monkeypatch, tmp_path, fake_binary):
    monkeypatch.setattr(cli, "_DEV_BIN", tmp_path / "bin" / "kimun")
    assert cli.resolve_binary(str(fake_binary)) == str(fake_binary)


def test_missing_binary_says_how_to_point_at_it(monkeypatch):
    monkeypatch.delenv(cli.BIN_ENV, raising=False)
    monkeypatch.setattr(cli.shutil, "which", lambda name: None)
    monkeypatch.setattr(cli, "_DEV_BIN", Path("/nonexistent/bin/kimun"))
    with pytest.raises(FileNotFoundError, match="KIMUN_BIN"):
        cli.resolve_binary()


def test_format_json_goes_first_and_the_command_follows():
    assert cli.command_argv(["declare", "read"]) == ["--format", "json", "declare", "read"]


def test_parse_envelope_takes_the_json_object():
    assert cli.parse_envelope('{"ok": true}') == {"ok": True}


def test_parse_envelope_ignores_a_banner_before_it():
    assert cli.parse_envelope('warning: something\n{"ok": true, "data": {}}') == {
        "ok": True,
        "data": {},
    }


def test_parse_envelope_is_none_without_json():
    assert cli.parse_envelope("not json at all") is None
    assert cli.parse_envelope("") is None


def test_envelope_to_exit_mirrors_the_command():
    assert cli.envelope_to_exit({"ok": True}) == 0
    assert cli.envelope_to_exit({"ok": False, "exit": 6}) == 6
    assert cli.envelope_to_exit({"ok": False}) == 70


def test_run_returns_the_envelope_and_the_argv_it_built(answers, kimun_bin, tmp_path):
    log = answers({"declare read": {"ok": True, "command": "declare read",
                                    "data": {"root": str(tmp_path)}, "warnings": []}})
    result = cli.run(["declare", "read"], project=str(tmp_path))
    assert result.envelope["ok"] is True
    assert result.data == {"root": str(tmp_path)}
    assert result.exit == 0
    argv = json.loads(log.read_text().splitlines()[0])
    assert argv == ["--format", "json", "declare", "read"]


def test_run_cd_into_the_project(answers, kimun_bin, tmp_path):
    answers({"declare": {"ok": True, "data": {"cwd": "x"}}})
    project = tmp_path / "proj"
    project.mkdir()
    result = cli.run(["declare", "read"], project=str(project))
    assert result.data == {"cwd": "x"}


def test_a_failed_envelope_raises_kimun_error_with_type_message_data_exit(answers, kimun_bin):
    answers({"pkg check": {"ok": False,
                           "error": {"type": "pkg/check-failed",
                                     "message": "2 package violation(s) found",
                                     "data": {"findings": [{"code": "pkg/lock-missing"}]}},
                           "exit": 1}})
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["pkg", "check"])
    error = caught.value
    assert error.type == "pkg/check-failed"
    assert error.message == "2 package violation(s) found"
    assert error.data["findings"][0]["code"] == "pkg/lock-missing"
    assert error.exit == 1


def test_an_unknown_command_answer_is_reported_as_it_came(answers, kimun_bin):
    answers({})
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["nope"])
    assert caught.value.type == "cli/usage"
    assert caught.value.exit == 6


def test_stdout_without_an_envelope_is_cli_unexpected(monkeypatch, kimun_bin):
    monkeypatch.setenv("FAKE_KIMUN_RAW", "boom: no json here\n")
    monkeypatch.setenv("FAKE_KIMUN_RAW_EXIT", "70")
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["declare", "read"])
    assert caught.value.type == "cli/unexpected"
    assert caught.value.exit == 70
    assert caught.value.stdout.startswith("boom")


def test_a_binary_that_writes_nothing_is_named_as_such(monkeypatch, kimun_bin):
    """The stub only records argv; an older kimun can exit 0 with an empty stdout."""
    monkeypatch.setenv("FAKE_KIMUN_RAW", "")
    monkeypatch.setenv("FAKE_KIMUN_RAW_EXIT", "0")
    with pytest.raises(cli.KimunError) as caught:
        cli.run(["include", "check"])
    error = caught.value
    assert error.type == "cli/unexpected"
    assert error.data["empty-stdout"] is True
    assert "wrote nothing on stdout" in error.message
    assert "KIMUN_BIN" in error.message
    assert error.data["binary"].endswith("kimun-fake")
