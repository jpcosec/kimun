"""`kimun.grep`: the `grep` command over the command line (18 §6)."""

from __future__ import annotations

import json

import pytest

from kimun import KimunError, grep

HITS = {"ok": True, "command": "grep",
        "data": {"matches": [{"path": "a.md", "line": 2, "column": 1, "text": "needle",
                              "before": [], "after": []}],
                 "files-searched": 3, "truncated": False}}


def test_grep_builds_its_argv(answers, kimun_bin, tmp_path):
    log = answers({"grep": HITS})
    data = grep.grep("nee+dle", str(tmp_path), glob=["src/**/*.py", "*.md"],
                     ignore_case=True, context=2, limit=5)
    assert data["files-searched"] == 3
    assert data["matches"][0]["path"] == "a.md"
    assert json.loads(log.read_text().splitlines()[0]) == [
        "--format", "json", "grep", "--glob", "src/**/*.py", "--glob", "*.md",
        "--ignore-case", "--context", "2", "--limit", "5", "--", "nee+dle"]


def test_grep_literal_and_single_glob(answers, kimun_bin, tmp_path):
    log = answers({"grep": HITS})
    grep.grep("a.c", str(tmp_path), glob="*.md", literal=True)
    assert json.loads(log.read_text().splitlines()[0]) == [
        "--format", "json", "grep", "--glob", "*.md", "--literal", "--", "a.c"]


def test_a_bad_regex_is_a_kimun_error(answers, kimun_bin, tmp_path):
    answers({"grep": {"ok": False, "exit": 6,
                      "error": {"type": "cli/usage", "message": 'bad regular expression "("',
                                "data": {"pattern": "("}}}})
    with pytest.raises(KimunError) as raised:
        grep.grep("(", str(tmp_path))
    assert raised.value.exit == 6
    assert raised.value.type == "cli/usage"
