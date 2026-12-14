"""Integration: the `graphui` plugin, mounted by a relative lock path (docs/v2/18 §6).

Skipped twice over, because it needs both halves of the world: a real `kimun` binary
(`KIMUN_BIN`, the same gate as `test_real_binary.py`) and the sibling plugin repository
`kimun-plugin-graphui` next to this checkout. Neither is required to run the rest of the
suite; with both present it proves the wrapper can drive a governed Ring 4 command that a
host mounted by `kimun.lock.edn` — which is what the plugin exists for.

`KIMUN_POD` may be needed, like any other command: it is inherited from the environment,
never guessed.
"""

from __future__ import annotations

import json
import os
import subprocess
from pathlib import Path

import pytest

from kimun import cli

PLUGIN_REPO = Path("/home/jp/proyectos/kimun-plugins/kimun-plugin-graphui")

pytestmark = [
    pytest.mark.real,
    pytest.mark.skipif(
        not PLUGIN_REPO.is_dir(),
        reason=f"sibling plugin repository not present: {PLUGIN_REPO}",
    ),
]
REPO = Path(__file__).resolve().parents[2]

APP = """(ns app
  (:require [graphui.onto :as g]))

(relation owns "A project owns a component.")
(relation calls "A component calls another.")

(owns app/api app/db)
(calls app/api app/worker)
"""


def _host(tmp_path: Path) -> Path:
    """A host project whose lock pins the plugin's two packages by a relative path."""
    onto = PLUGIN_REPO / "packages" / "graphui" / "onto"
    ring4 = PLUGIN_REPO / "packages" / "graphui" / "cli"
    host = tmp_path / "host"
    (host / "kimun").mkdir(parents=True)
    # `:id` is an EDN symbol and `:path` a string; the paths escape the host root.
    onto_rel = os.path.relpath(onto, host)
    ring4_rel = os.path.relpath(ring4, host)
    (host / "kimun.lock.edn").write_text(
        "[\n"
        f' {{:id graphui/onto :path {json.dumps(onto_rel)}}}\n'
        f' {{:id graphui/cli :path {json.dumps(ring4_rel)}}}\n'
        "]\n",
        encoding="utf-8",
    )
    (host / "kimun" / "app.clj").write_text(APP, encoding="utf-8")
    subprocess.run(["git", "init", "-q"], cwd=host, check=False)
    return host


@pytest.fixture()
def host(tmp_path: Path) -> Path:
    return _host(tmp_path)


def test_pkg_check_resolves_the_plugin_from_the_lock(host: Path):
    result = cli.run(["pkg", "check"], project=str(host))
    assert result.envelope["ok"] is True
    assert result.data["by-origin"]["locked"] == 2, result.data
    assert result.data["findings"] == []


def test_graphui_snapshot_emits_the_contract(host: Path):
    result = cli.run(["graphui", "snapshot"], project=str(host))
    data = result.data
    assert data["metadata"]["snapshot_version"] == "kimun-graphui-1"
    nodes = {node["id"]: node for node in data["nodes"]}
    assert "term:app/api" in nodes
    assert nodes["term:app/api"]["node_type"] == "term"
    assert nodes["term:app/api"]["label"] == "api"
    edges = {(e["source"], e["relation_type"], e["target"]) for e in data["edges"]}
    assert ("term:app/api", "app/owns", "term:app/db") in edges
    assert ("term:app/api", "app/calls", "term:app/worker") in edges
    assert data["metadata"]["counts"] == {"nodes": 3, "edges": 2}


def test_a_node_has_no_position_when_there_is_no_layout(host: Path):
    data = cli.run(["graphui", "snapshot"], project=str(host)).data
    for node in data["nodes"]:
        assert "position" not in node, node
        # "proposition" (an edge's metadata key) is not a position: compare keys, not text.
        assert not any("position" == str(key) for key in node)
    assert not any("position" == str(key) for key in data["metadata"])
