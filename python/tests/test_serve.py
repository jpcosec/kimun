"""`kimun.serve`: the HTTP client over real `urllib`, against a local stub server.

The stub is a test double for the *network boundary* (a `http.server` answering canned
envelopes); the client itself builds real requests, sends real bytes and parses real JSON.
"""

from __future__ import annotations

import json
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import pytest

from kimun import KimunError, serve


class _Handler(BaseHTTPRequestHandler):
    answers = {}
    seen = []

    def log_message(self, *args):  # silence the test output
        pass

    def _answer(self, method):
        _Handler.seen.append((method, self.path, dict(self.headers), self._body()))
        key = f"{method} {self.path.split('?')[0]}"
        status, payload = _Handler.answers.get(key, (404, {"ok": False, "error": {
            "type": "serve/not-found", "message": f"no route {key}", "data": {}}, "exit": 5}))
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _body(self):
        length = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(length).decode("utf-8") if length else ""

    def do_GET(self):
        self._answer("GET")

    def do_POST(self):
        self._answer("POST")


@pytest.fixture()
def server():
    httpd = HTTPServer(("127.0.0.1", 0), _Handler)
    thread = threading.Thread(target=httpd.serve_forever, daemon=True)
    thread.start()
    _Handler.answers = {}
    _Handler.seen = []
    host, port = httpd.server_address[:2]
    try:
        yield f"http://{host}:{port}"
    finally:
        httpd.shutdown()
        httpd.server_close()


def test_health_reads_the_envelope_data(server):
    _Handler.answers["GET /health"] = (200, {"ok": True, "data": {"status": "ok"}})
    assert serve.client(server).health() == {"status": "ok"}


def test_every_read_route_uses_get_and_its_query(server):
    for path in ("/stores/sense", "/schema", "/api/types", "/graph", "/api/graph", "/ast",
                 "/extract", "/render"):
        _Handler.answers[f"GET {path}"] = (200, {"ok": True, "data": {"path": path}})
    client = serve.client(server)
    assert client.sense()["path"] == "/stores/sense"
    assert client.schema()["path"] == "/schema"
    assert client.types()["path"] == "/api/types"
    assert client.graph()["path"] == "/api/graph", "the node/link graph, not the view list"
    _Handler.answers["GET /api/graph"] = (200, {"ok": True, "data": {"value": {"nodes": [],
                                                                              "edges": [],
                                                                              "stats": {}}}})
    assert client.graph() == {"nodes": [], "edges": [], "stats": {}}, "unwrapped from the eval envelope"
    assert client.documents()["path"] == "/graph"
    assert client.ast("docs/x.md")["path"] == "/ast"
    assert client.extract("docs/x.md", model="X")["path"] == "/extract"
    assert client.render(doc="docs/x.md")["path"] == "/render"


def test_graph_passes_its_filters_as_the_query(server):
    _Handler.answers["GET /api/graph"] = (200, {"ok": True, "data": {"value": {"nodes": [],
                                                                            "edges": [],
                                                                            "stats": {}}}})
    client = serve.client(server)
    client.graph()
    client.graph(relation="app/depends-on", kind="term", limit=5)
    assert [path for _, path, _, _ in _Handler.seen] == [
        "/api/graph",
        "/api/graph?relation=app%2Fdepends-on&kind=term&limit=5",
    ]


def test_ast_sends_the_doc_as_a_query_parameter(server):
    _Handler.answers["GET /ast"] = (200, {"ok": True, "data": {}})
    serve.client(server).ast("docs/x.md")
    method, path, _, _ = _Handler.seen[-1]
    assert method == "GET"
    assert path == "/ast?doc=docs%2Fx.md"


def test_the_graph_traversals_use_their_route_and_query(server):
    routes = ["/api/graph/node", "/api/graph/edges-from", "/api/graph/edges-to",
              "/api/graph/neighbors", "/api/graph/descendants", "/api/graph/parent",
              "/api/graph/roots", "/api/graph/cycles", "/api/graph/export",
              "/api/graph/find", "/api/graph/path", "/api/graph/order",
              "/api/graph/components", "/api/graph/similar"]
    for path in routes:
        _Handler.answers[f"GET {path}"] = (200, {"ok": True, "data": {"route": path}})
    client = serve.client(server)
    assert client.graph_node("a/b")["route"] == "/api/graph/node"
    assert client.graph_edges_from("a/b")["route"] == "/api/graph/edges-from"
    assert client.graph_edges_to("a/b")["route"] == "/api/graph/edges-to"
    assert client.graph_neighbors("a/b")["route"] == "/api/graph/neighbors"
    client.graph_neighbors("a/b", relation="app/depends-on")
    assert client.graph_descendants("a/b", "app/depends-on")["route"] == "/api/graph/descendants"
    assert client.graph_parent("a/b", "app/depends-on")["route"] == "/api/graph/parent"
    assert client.graph_roots("app/depends-on")["route"] == "/api/graph/roots"
    client.graph_cycles()
    client.graph_cycles(relation="app/depends-on", limit=5)
    client.graph_export()
    client.graph_export("app/depends-on")
    client.graph_find("a/b")
    client.graph_find("a/b", kind="term", limit=3)
    assert client.graph_path("a/b", "c/d", relation="app/depends-on")["route"] == "/api/graph/path"
    client.graph_path("a/b", "c/d", directed=True)
    assert client.graph_order(relation="app/depends-on")["route"] == "/api/graph/order"
    assert client.graph_components()["route"] == "/api/graph/components"
    assert client.graph_similar("a/b", relation="app/depends-on", limit=3)["route"] == "/api/graph/similar"
    assert [path for _, path, _, _ in _Handler.seen] == [
        "/api/graph/node?node=a%2Fb",
        "/api/graph/edges-from?node=a%2Fb",
        "/api/graph/edges-to?node=a%2Fb",
        "/api/graph/neighbors?node=a%2Fb",
        "/api/graph/neighbors?node=a%2Fb&relation=app%2Fdepends-on",
        "/api/graph/descendants?node=a%2Fb&relation=app%2Fdepends-on",
        "/api/graph/parent?node=a%2Fb&relation=app%2Fdepends-on",
        "/api/graph/roots?relation=app%2Fdepends-on",
        "/api/graph/cycles",
        "/api/graph/cycles?relation=app%2Fdepends-on&limit=5",
        "/api/graph/export",
        "/api/graph/export?relation=app%2Fdepends-on",
        "/api/graph/find?q=a%2Fb",
        "/api/graph/find?q=a%2Fb&kind=term&limit=3",
        "/api/graph/path?from=a%2Fb&to=c%2Fd&relation=app%2Fdepends-on",
        "/api/graph/path?from=a%2Fb&to=c%2Fd&directed=true",
        "/api/graph/order?relation=app%2Fdepends-on",
        "/api/graph/components",
        "/api/graph/similar?node=a%2Fb&relation=app%2Fdepends-on&limit=3",
    ]


def test_eval_posts_the_code_and_is_read_only_by_default(server):
    _Handler.answers["POST /api/eval"] = (200, {"ok": True, "data": {"value": 1}})
    serve.client(server).eval_("(summary)")
    method, path, headers, body = _Handler.seen[-1]
    assert method == "POST"
    assert headers["Content-Type"] == "application/json"
    assert json.loads(body) == {"code": "(summary)", "write?": False}


def test_query_and_save_post_their_body(server):
    _Handler.answers["POST /db/query"] = (200, {"ok": True, "data": {"rows": []}})
    _Handler.answers["POST /save"] = (200, {"ok": True, "data": {"saved": True}})
    client = serve.client(server)
    assert client.query("(q)")  == {"rows": []}
    assert client.save("note", {"title": "T"}) == {"saved": True}
    assert json.loads(_Handler.seen[-2][3]) == {"query": "(q)"}
    assert json.loads(_Handler.seen[-1][3]) == {"doc": "note", "payload": {"title": "T"}}


def test_types_unwraps_the_eval_envelope(server):
    _Handler.answers["GET /api/types"] = (200, {"ok": True, "data": {"value": {"types": {"Task": {}},
                                                                            "bindings": [],
                                                                            "validation": {"ok?": True}}}})
    assert serve.client(server).types() == {"types": {"Task": {}}, "bindings": [],
                                            "validation": {"ok?": True}}


def test_save_needs_a_payload(server):
    with pytest.raises(ValueError, match="payload"):
        serve.client(server).save("note")


def test_save_batch_sends_changes_and_rejects_a_bad_action(server):
    _Handler.answers["POST /save"] = (200, {"ok": True, "data": {"saved": ["note"]}})
    client = serve.client(server)
    assert client.apply_changes([{"id": "note", "action": "update",
                                  "payload": {"title": "T"}}]) == {"saved": ["note"]}
    assert json.loads(_Handler.seen[-1][3]) == {
        "changes": [{"id": "note", "action": "update", "payload": {"title": "T"}}]}
    with pytest.raises(ValueError, match="create or update"):
        client.apply_changes([{"id": "note", "action": "delete"}])


def test_the_graph_analysis_routes_use_their_query(server):
    for path in ("/api/graph/path", "/api/graph/order", "/api/graph/components",
                 "/api/graph/similar"):
        _Handler.answers[f"GET {path}"] = (200, {"ok": True, "data": {"route": path}})
    client = serve.client(server)
    assert client.graph_path("a/b", "c/d")["route"] == "/api/graph/path"
    client.graph_path("a/b", "c/d", relation="app/depends-on", directed=True)
    assert client.graph_order()["route"] == "/api/graph/order"
    client.graph_order(relation="app/depends-on")
    assert client.graph_components()["route"] == "/api/graph/components"
    client.graph_components(relation="app/depends-on")
    assert client.graph_similar("a/b")["route"] == "/api/graph/similar"
    client.graph_similar("a/b", relation="app/depends-on", limit=4)
    assert [path for _, path, _, _ in _Handler.seen] == [
        "/api/graph/path?from=a%2Fb&to=c%2Fd",
        "/api/graph/path?from=a%2Fb&to=c%2Fd&relation=app%2Fdepends-on&directed=true",
        "/api/graph/order",
        "/api/graph/order?relation=app%2Fdepends-on",
        "/api/graph/components",
        "/api/graph/components?relation=app%2Fdepends-on",
        "/api/graph/similar?node=a%2Fb",
        "/api/graph/similar?node=a%2Fb&relation=app%2Fdepends-on&limit=4",
    ]


def test_catalog_plugins_models_doctor_lint_and_detector_use_their_routes(server):
    for path in ("/api/catalog", "/db/summary", "/api/plugins", "/api/models",
                 "/api/models/show", "/api/models/check", "/doctor", "/lint",
                 "/detector/status"):
        _Handler.answers[f"GET {path}"] = (200, {"ok": True, "data": {"route": path}})
    _Handler.answers["GET /api/catalog"] = (200, {"ok": True, "data": {"value": {"commands": []}}})
    _Handler.answers["GET /db/summary"] = (200, {"ok": True, "data": {"value": {"types": 2}}})
    client = serve.client(server)
    assert client.catalog() == {"commands": []}, "unwrapped from the eval envelope"
    assert client.db_summary() == {"types": 2}
    assert client.plugins()["route"] == "/api/plugins"
    assert client.models()["route"] == "/api/models"
    assert client.models_show("Base")["route"] == "/api/models/show"
    client.models_check()
    client.models_check("Base")
    client.doctor()
    client.doctor(only="anchors")
    assert client.lint()["route"] == "/lint"
    assert client.detector_status()["route"] == "/detector/status"
    assert [path for _, path, _, _ in _Handler.seen] == [
        "/api/catalog", "/db/summary", "/api/plugins", "/api/models",
        "/api/models/show?name=Base", "/api/models/check",
        "/api/models/check?name=Base", "/doctor", "/doctor?only=anchors", "/lint",
        "/detector/status",
    ]


def test_fields_author_types_check_and_stores_health_use_their_routes(server):
    for path in ("/fields", "/api/author/document", "/types/check", "/stores/health"):
        _Handler.answers[f"GET {path}"] = (200, {"ok": True, "data": {"route": path}})
    client = serve.client(server)
    assert client.fields("docs/x.md")["route"] == "/fields"
    client.fields("docs/x.md", path="title")
    assert client.author_document("docs/x.md")["route"] == "/api/author/document"
    assert client.types_check()["route"] == "/types/check"
    assert client.stores_health()["route"] == "/stores/health"
    assert [path for _, path, _, _ in _Handler.seen] == [
        "/fields?doc=docs%2Fx.md",
        "/fields?doc=docs%2Fx.md&path=title",
        "/api/author/document?path=docs%2Fx.md",
        "/types/check",
        "/stores/health",
    ]


def test_author_save_and_declare_post_their_bodies(server):
    _Handler.answers["POST /api/author/save"] = (200, {"ok": True,
                                                   "data": {"path": "docs/x.md",
                                                            "written": True}})
    _Handler.answers["POST /api/author/declare"] = (200, {"ok": True,
                                                        "data": {"added": True}})
    client = serve.client(server)
    assert client.author_save("docs/x.md", content="# X\n")["written"] is True
    client.author_save("docs/x.md", blocks=[{"id": "b1", "content": "x"}])
    client.author_declare("kimun/app.clj", "(isa a b)")
    client.author_declare("kimun/app.clj", "(isa a b)", context="c")
    bodies = [json.loads(seen[3]) for seen in _Handler.seen]
    assert bodies == [
        {"path": "docs/x.md", "content": "# X\n"},
        {"path": "docs/x.md", "blocks": [{"id": "b1", "content": "x"}]},
        {"to": "kimun/app.clj", "form": "(isa a b)"},
        {"to": "kimun/app.clj", "form": "(isa a b)", "context": "c"},
    ]
    assert all(seen[0] == "POST" for seen in _Handler.seen)
    assert all(seen[2]["Content-Type"] == "application/json" for seen in _Handler.seen)


def test_the_token_goes_as_a_bearer_header(server):
    _Handler.answers["GET /health"] = (200, {"ok": True, "data": {}})
    serve.client(server, token="s3cret").health()
    assert _Handler.seen[-1][2]["Authorization"] == "Bearer s3cret"


def test_a_failed_envelope_becomes_kimun_error(server):
    _Handler.answers["GET /schema"] = (200, {"ok": False,
                                             "error": {"type": "schema/missing",
                                                       "message": "no schema declared",
                                                       "data": {"root": "/proj"}},
                                             "exit": 1})
    with pytest.raises(KimunError) as caught:
        serve.client(server).schema()
    assert caught.value.type == "schema/missing"
    assert caught.value.exit == 1
    assert caught.value.data == {"root": "/proj"}


def test_an_unknown_route_is_the_servers_own_error(server):
    with pytest.raises(KimunError) as caught:
        serve.client(server).health()
    assert caught.value.type == "serve/not-found"
    assert caught.value.exit == 5


def test_an_unreachable_server_is_serve_unreachable():
    client = serve.Client(base_url="http://127.0.0.1:1", timeout=1.0)
    with pytest.raises(KimunError) as caught:
        client.health()
    assert caught.value.type == "serve/unreachable"
    assert caught.value.exit == 5
