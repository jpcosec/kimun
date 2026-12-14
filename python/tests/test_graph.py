"""`kimun.graph`: the `graph` group over the command line."""

from __future__ import annotations

import json

import pytest

from kimun import KimunError, graph

GRAPH = {"ok": True, "command": "graph data", "data": {"nodes": [], "edges": []}}


def test_data_builds_the_filters(answers, kimun_bin, tmp_path):
    log = answers({"graph data": GRAPH})
    data = graph.data(str(tmp_path), relation="app/depends-on", kind="term", limit=5)
    assert data == {"nodes": [], "edges": []}
    assert json.loads(log.read_text().splitlines()[0]) == [
        "--format", "json", "graph", "data", "--relation", "app/depends-on",
        "--kind", "term", "--limit", "5"]


def test_the_single_node_commands_name_their_argument(answers, kimun_bin, tmp_path):
    log = answers({"graph node": {"ok": True, "data": {}},
                   "graph edges-from": {"ok": True, "data": {}},
                   "graph edges-to": {"ok": True, "data": {}},
                   "graph neighbors": {"ok": True, "data": {}}})
    root = str(tmp_path)
    graph.node("a/b", root)
    graph.edges_from("a/b", root)
    graph.edges_to("a/b", root)
    graph.neighbors("a/b", root, relation="app/depends-on")
    commands = [json.loads(line)[2:] for line in log.read_text().splitlines()]
    assert commands[0] == ["graph", "node", "a/b"]
    assert commands[1] == ["graph", "edges-from", "a/b"]
    assert commands[2] == ["graph", "edges-to", "a/b"]
    assert commands[3] == ["graph", "neighbors", "a/b", "--relation", "app/depends-on"]


def test_the_traversals_always_pass_the_relation(answers, kimun_bin, tmp_path):
    log = answers({"graph descendants": {"ok": True, "data": {}},
                   "graph parent": {"ok": True, "data": {}},
                   "graph roots": {"ok": True, "data": {}}})
    root = str(tmp_path)
    graph.descendants("a/b", root, relation="app/depends-on")
    graph.parent("a/b", root, relation="app/depends-on")
    graph.roots(root, relation="app/depends-on")
    commands = [json.loads(line)[2:] for line in log.read_text().splitlines()]
    assert commands[0] == ["graph", "descendants", "a/b", "--relation", "app/depends-on"]
    assert commands[1] == ["graph", "parent", "a/b", "--relation", "app/depends-on"]
    assert commands[2] == ["graph", "roots", "--relation", "app/depends-on"]


def test_path_order_components_and_similar_build_their_argv(answers, kimun_bin, tmp_path):
    log = answers({"graph path": {"ok": True, "data": {"path": None, "length": None}},
                   "graph order": {"ok": True, "data": {}},
                   "graph components": {"ok": True, "data": {}},
                   "graph similar": {"ok": True, "data": {}}})
    root = str(tmp_path)
    assert graph.path("a/b", "c/d", root)["path"] is None
    graph.path("a/b", "c/d", root, relation="app/depends-on", directed=True)
    graph.order(root)
    graph.order(root, relation="app/depends-on")
    graph.components(root)
    graph.similar("a/b", root, relation="app/depends-on", limit=4)
    commands = [json.loads(line)[2:] for line in log.read_text().splitlines()]
    assert commands[0] == ["graph", "path", "a/b", "c/d"]
    assert commands[1] == ["graph", "path", "a/b", "c/d", "--relation", "app/depends-on",
                           "--directed"]
    assert commands[2] == ["graph", "order"]
    assert commands[3] == ["graph", "order", "--relation", "app/depends-on"]
    assert commands[4] == ["graph", "components"]
    assert commands[5] == ["graph", "similar", "a/b", "--relation", "app/depends-on",
                           "--limit", "4"]


def test_order_reports_a_cycle_as_kimun_error(answers, kimun_bin, tmp_path):
    answers({"graph order": {"ok": False, "exit": 3,
                             "error": {"type": "graph/cycle",
                                       "message": "the relation closes a cycle"}}})
    with pytest.raises(KimunError) as caught:
        graph.order(str(tmp_path))
    assert caught.value.type == "graph/cycle"
    assert caught.value.exit == 3


def test_find_cycles_and_export_build_their_flags(answers, kimun_bin, tmp_path):
    log = answers({"graph find": {"ok": True, "data": {}},
                   "graph cycles": {"ok": True, "data": {}},
                   "graph export": {"ok": True,
                                    "data": {"path": "graph.json", "nodes": 2, "links": 1}}})
    root = str(tmp_path)
    graph.find("a/b", root, kind="term", limit=3)
    graph.cycles(root, relation="app/depends-on")
    data = graph.export(root, relation="app/depends-on", output="graph.json")
    assert data["path"] == "graph.json"
    commands = [json.loads(line)[2:] for line in log.read_text().splitlines()]
    assert commands[0] == ["graph", "find", "a/b", "--kind", "term", "--limit", "3"]
    assert commands[1] == ["graph", "cycles", "--relation", "app/depends-on"]
    assert commands[2] == ["graph", "export", "--relation", "app/depends-on",
                           "-o", "graph.json"]


def test_a_usage_error_is_propagated_with_its_exit(answers, kimun_bin, tmp_path):
    answers({"graph parent": {"ok": False, "exit": 6,
                              "error": {"type": "cli/usage",
                                        "message": "`graph parent` needs one node ID"}}})
    with pytest.raises(KimunError) as caught:
        graph.parent("", str(tmp_path), relation="app/depends-on")
    assert caught.value.type == "cli/usage"
    assert caught.value.exit == 6


def test_path_order_components_and_similar_build_their_argv(answers, kimun_bin, tmp_path):
    log = answers({"graph path": {"ok": True, "data": {}},
                   "graph order": {"ok": True, "data": {}},
                   "graph components": {"ok": True, "data": {}},
                   "graph similar": {"ok": True, "data": {}}})
    root = str(tmp_path)
    graph.path("a/b", "c/d", root, relation="app/depends-on", directed=True)
    graph.order(root, relation="app/depends-on")
    graph.components(root)
    graph.similar("a/b", root, relation="app/depends-on", limit=5)
    commands = [json.loads(line)[2:] for line in log.read_text().splitlines()]
    assert commands[0] == ["graph", "path", "a/b", "c/d", "--relation", "app/depends-on",
                           "--directed"]
    assert commands[1] == ["graph", "order", "--relation", "app/depends-on"]
    assert commands[2] == ["graph", "components"]
    assert commands[3] == ["graph", "similar", "a/b", "--relation", "app/depends-on",
                           "--limit", "5"]
