"""The §6 surface exists: every documented name is importable, and none of it is sldb."""

from __future__ import annotations

import ast
import pathlib

import kimun

SURFACE = {
    "cli": ["run", "envelope_to_exit", "Envelope", "KimunResult", "KimunError",
            "resolve_binary", "parse_envelope", "command_argv", "BIN_ENV"],
    "ingest": ["ingest_v1", "Document", "Lost", "Ingest", "LOSS_REASONS"],
    "models": ["extract", "render", "validate"],
    "declare": ["read", "add", "remove", "anchors", "terms", "about", "members",
                "generate", "preview"],
    "graph": ["data", "cycles", "node", "edges_from", "edges_to", "neighbors",
              "descendants", "parent", "roots", "find", "export", "path", "order",
              "components", "similar"],
    "packages": ["check", "list", "list_packages", "locked", "mount", "Package"],
    "include": ["check", "plan"],
    "serve": ["client", "Client", "DEFAULT_BASE_URL"],
}


def test_every_documented_name_is_importable():
    for module_name, names in SURFACE.items():
        module = getattr(kimun, module_name)
        for name in names:
            assert hasattr(module, name), f"kimun.{module_name}.{name}"


def test_envelope_is_the_result_type_under_the_documented_name():
    assert kimun.cli.Envelope is kimun.cli.KimunResult
    assert kimun.Envelope is kimun.KimunResult
    assert "Envelope" in kimun.__all__


def test_packages_list_is_the_documented_name_for_list_packages():
    assert kimun.packages.list is not kimun.packages.list_packages
    for name in ("list", "list_packages"):
        assert callable(getattr(kimun.packages, name))


def test_the_package_exports_the_core_types():
    for name in ("run", "KimunError", "KimunResult", "envelope_to_exit", "resolve_binary"):
        assert name in kimun.__all__
        assert hasattr(kimun, name)


def test_the_serve_client_offers_the_documented_routes():
    client = kimun.serve.client("http://127.0.0.1:1")
    for method in ("health", "sense", "schema", "graph", "ast", "extract", "render",
                   "eval_", "graph_node", "graph_edges_from", "graph_edges_to",
                   "graph_neighbors", "graph_descendants", "graph_parent", "graph_roots",
                   "graph_cycles", "graph_export", "graph_find", "graph_path",
                   "graph_order", "graph_components", "graph_similar", "catalog",
                   "db_summary", "plugins", "models", "models_show", "models_check",
                   "doctor", "lint", "detector_status", "fields", "author_document",
                   "types_check", "stores_health", "author_save", "author_declare"):
        assert callable(getattr(client, method)), method


def test_nothing_here_imports_sldb():
    root = pathlib.Path(kimun.__file__).parent
    offenders = []
    for path in root.rglob("*.py"):
        tree = ast.parse(path.read_text(encoding="utf-8"))
        for node in ast.walk(tree):
            if isinstance(node, ast.Import):
                names = [alias.name for alias in node.names]
            elif isinstance(node, ast.ImportFrom):
                names = [node.module or ""]
            else:
                continue
            offenders += [(path.name, n) for n in names if n.split(".")[0] == "sldb"]
    assert offenders == []
