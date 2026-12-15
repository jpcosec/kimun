"""`kimun.search`: the `search` command over the command line (18 §6, K6)."""

from __future__ import annotations

import json

from kimun import search

HITS = {"ok": True, "command": "search",
        "data": {"query": "datalevin compact", "options": {"k": 2},
                 "hits": [{"id": "store/datalevin", "title": "Datalevin store",
                           "score": 1.5, "tags": ["store/Engine"]}]}}


def test_search_builds_its_argv(answers, kimun_bin, tmp_path):
    log = answers({"search": HITS})
    data = search.search("datalevin compact", str(tmp_path), k=2, klass="store/Engine")
    assert data["hits"][0]["id"] == "store/datalevin"
    assert data["hits"][0]["title"] == "Datalevin store"
    assert json.loads(log.read_text().splitlines()[0]) == [
        "--format", "json", "search", "datalevin compact",
        "--k", "2", "--class", "store/Engine"]


def test_search_without_options(answers, kimun_bin, tmp_path):
    log = answers({"search": HITS})
    search.search("datalevin", str(tmp_path))
    assert json.loads(log.read_text().splitlines()[0]) == [
        "--format", "json", "search", "datalevin"]
