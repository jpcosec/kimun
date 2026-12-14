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


def test_ast_sends_the_doc_as_a_query_parameter(server):
    _Handler.answers["GET /ast"] = (200, {"ok": True, "data": {}})
    serve.client(server).ast("docs/x.md")
    method, path, _, _ = _Handler.seen[-1]
    assert method == "GET"
    assert path == "/ast?doc=docs%2Fx.md"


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
