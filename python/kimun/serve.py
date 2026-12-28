"""Client for `kimun serve`: the HTTP surface over the same envelope.

Routes and methods are the ones `kimun.face.http.routes` registers
(`src/kimun/face/http/routes.cljc:268-289`): `GET /health`, `GET /stores/sense`,
`GET /schema`, `GET /graph`, `GET /ast`, `GET /fields`, `GET /extract`, `GET /render`,
`POST /db/query`, `POST /api/eval`. Standard library only (`urllib`), like the CLI side:
the server answers an envelope, so the same `KimunError` covers both.
"""

from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request
from dataclasses import dataclass
from typing import Any, Mapping, Optional, Sequence

from .cli import KimunError, envelope_to_exit

DEFAULT_BASE_URL = "http://127.0.0.1:8787"

#: How long a request may take before we give up, in seconds.
DEFAULT_TIMEOUT = 120.0


@dataclass
class Client:
    """A `kimun serve` client: `Client("http://host:port", token="...")`.

    `token` is sent as `Authorization: Bearer TOKEN`, which is what the server requires
    outside loopback (`src/kimun/face/http/guard.cljc`). Every method returns the
    envelope's `data` and raises `KimunError` when the server answers `ok: false`.
    """

    base_url: str = DEFAULT_BASE_URL
    token: Optional[str] = None
    timeout: float = DEFAULT_TIMEOUT

    # -- transport -----------------------------------------------------------------

    def _request(self, method: str, path: str, *, query: Optional[Mapping[str, Any]] = None,
                 body: Optional[Mapping[str, Any]] = None) -> Mapping[str, Any]:
        url = self.base_url.rstrip("/") + path
        if query:
            clean = {k: v for k, v in query.items() if v is not None}
            if clean:
                url = url + "?" + urllib.parse.urlencode(clean)
        data = None
        headers = {"Accept": "application/json"}
        if body is not None:
            data = json.dumps(body).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
        request = urllib.request.Request(url, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(request, timeout=self.timeout) as response:
                payload = response.read().decode("utf-8")
        except urllib.error.HTTPError as error:
            payload = error.read().decode("utf-8")
            envelope = _parse(payload)
            if envelope is None:
                raise KimunError("serve/http-error", f"HTTP {error.code}",
                                 {"path": path, "body": payload[:2000]}, envelope_to_exit({}))
            self._raise_if_failed(envelope)
            raise KimunError("serve/http-error", f"HTTP {error.code}", {"path": path},
                             envelope_to_exit(envelope))
        except urllib.error.URLError as error:
            raise KimunError("serve/unreachable", f"cannot reach {url}: {error.reason}",
                             {"path": path}, 5)
        envelope = _parse(payload)
        if envelope is None:
            raise KimunError("serve/no-envelope", f"{path} did not answer an envelope",
                             {"path": path, "body": payload[:2000]}, 70)
        self._raise_if_failed(envelope)
        return envelope

    @staticmethod
    def _raise_if_failed(envelope: Mapping[str, Any]) -> None:
        if envelope.get("ok"):
            return
        error = envelope.get("error") or {}
        raise KimunError(str(error.get("type") or "serve/error"),
                         str(error.get("message") or ""),
                         error.get("data") or {},
                         envelope_to_exit(envelope))

    def data(self, method: str, path: str, **kwargs: Any) -> Mapping[str, Any]:
        """The `data` of the envelope answered by `method path` (escape hatch)."""
        return self._request(method, path, **kwargs).get("data") or {}

    # -- routes --------------------------------------------------------------------

    def health(self) -> Mapping[str, Any]:
        """`GET /health` -> `{:status :verdict :moved :loose :missing}`."""
        return self.data("GET", "/health")

    def sense(self) -> Mapping[str, Any]:
        """`GET /stores/sense`: one read-only observation of the project."""
        return self.data("GET", "/stores/sense")

    def schema(self) -> Mapping[str, Any]:
        """`GET /schema`: `{models, unavailable}` — the store-era model list.

        On a project without a store it is empty (probed 2026-12-13). The live answer to "what
        types does this project declare" is `types()`.
        """
        return self.data("GET", "/schema")

    def types(self) -> Mapping[str, Any]:
        """`GET /api/types`: `{types, bindings, validation}` — what the project declares today.

        A command route over `eval`, so the answer arrives under `value`; it is unwrapped here
        for the same reason `graph()` unwraps it.
        """
        data = self.data("GET", "/api/types")
        return data.get("value") or data

    def graph(self, relation: Optional[str] = None, kind: Optional[str] = None,
              limit: Optional[int] = None) -> Mapping[str, Any]:
        """`GET /api/graph[?relation=R&kind=K&limit=N]`: the propositions as a node/link graph.

        `{nodes, edges, stats}` — the same shape `kimun graph data` prints and the graphui
        plugin's contract mirrors (docs/v2/18). It is **not** `GET /graph`, which answers
        `{documents, unavailable}`: that is the store-era view list, empty on a project without
        a store (`src/kimun/face/http/routes.cljc:275` vs `:285`, `views.cljc`).
        """
        data = self.data("GET", "/api/graph",
                         query={"relation": relation, "kind": kind, "limit": limit})
        # The route is a command route over `eval`, so the graph arrives under `value`: a
        # caller asking for the graph should not have to know that.
        return data.get("value") or data

    def graph_node(self, node: str) -> Mapping[str, Any]:
        """`GET /api/graph/node?node=ID`: one node with what leaves and reaches it."""
        return self.data("GET", "/api/graph/node", query={"node": node})

    def graph_edges_from(self, node: str) -> Mapping[str, Any]:
        """`GET /api/graph/edges-from?node=ID`: the propositions whose subject is ID."""
        return self.data("GET", "/api/graph/edges-from", query={"node": node})

    def graph_edges_to(self, node: str) -> Mapping[str, Any]:
        """`GET /api/graph/edges-to?node=ID`: the propositions whose object is ID."""
        return self.data("GET", "/api/graph/edges-to", query={"node": node})

    def graph_neighbors(self, node: str, relation: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /api/graph/neighbors?node=ID[&relation=R]`: the propositions of a node."""
        return self.data("GET", "/api/graph/neighbors",
                         query={"node": node, "relation": relation})

    def graph_descendants(self, node: str, relation: str) -> Mapping[str, Any]:
        """`GET /api/graph/descendants?node=ID&relation=R`: the closure of R from ID."""
        return self.data("GET", "/api/graph/descendants",
                         query={"node": node, "relation": relation})

    def graph_parent(self, node: str, relation: str) -> Mapping[str, Any]:
        """`GET /api/graph/parent?node=ID&relation=R`: the nodes that reach ID in one step."""
        return self.data("GET", "/api/graph/parent",
                         query={"node": node, "relation": relation})

    def graph_roots(self, relation: str) -> Mapping[str, Any]:
        """`GET /api/graph/roots?relation=R`: the tops of relation R."""
        return self.data("GET", "/api/graph/roots", query={"relation": relation})

    def graph_cycles(self, relation: Optional[str] = None, limit: Optional[int] = None
                     ) -> Mapping[str, Any]:
        """`GET /api/graph/cycles[?relation=R&limit=N]`: the relations that close a cycle."""
        return self.data("GET", "/api/graph/cycles",
                         query={"relation": relation, "limit": limit})

    def graph_export(self, relation: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /api/graph/export[?relation=R]`: the whole graph as a node-link map."""
        return self.data("GET", "/api/graph/export", query={"relation": relation})

    def graph_find(self, text: str, kind: Optional[str] = None,
                   limit: Optional[int] = None) -> Mapping[str, Any]:
        """`GET /api/graph/find?q=TEXT[&kind=K&limit=N]`: nodes whose ID or label holds TEXT."""
        return self.data("GET", "/api/graph/find",
                         query={"q": text, "kind": kind, "limit": limit})

    def fields(self, doc: str, path: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /fields?doc=PATH[&path=FIELD]`: one field (with `path`) or all of a document."""
        return self.data("GET", "/fields", query={"doc": doc, "path": path})

    def author_document(self, path: str) -> Mapping[str, Any]:
        """`GET /api/author/document?path=`: blocks, locators, AST outline and types."""
        return self.data("GET", "/api/author/document", query={"path": path})

    def author_save(self, path: str, *, blocks: Optional[Sequence[Mapping[str, Any]]] = None,
                    content: Optional[str] = None, expected_hash: Optional[str] = None,
                    base: Optional[str] = None) -> Mapping[str, Any]:
        """`POST /api/author/save` `{path, blocks|content, expected_hash?, base?}`: save edited
        blocks or full text. Over an existing file `expected_hash` (the content hash of the
        version read) is required; with `base`, the text read, a stale save is merged.

        With `blocks` the route calls `save-blocks!`; with `content` it calls `write-file!`.
        Both answer `{path, written, document}`.
        """
        body: dict = {"path": path}
        if content is not None:
            body["content"] = content
        elif blocks is not None:
            body["blocks"] = list(blocks)
        if expected_hash:
            body["expected_hash"] = expected_hash
        if base is not None:
            body["base"] = base
        return self.data("POST", "/api/author/save", body=body)

    def author_declare(self, to: str, form: str, context: Optional[str] = None
                       ) -> Mapping[str, Any]:
        """`POST /api/author/declare` `{to, form, context?}`: validate and append one form."""
        body: dict = {"to": to, "form": form}
        if context:
            body["context"] = context
        return self.data("POST", "/api/author/declare", body=body)

    def author_edit(self, path: str, edits: Sequence[Mapping[str, Any]], expected_hash: str,
                    *, actor: Optional[str] = None, reason: Optional[str] = None,
                    group: Optional[str] = None) -> Mapping[str, Any]:
        """`POST /api/author/edit` `{path, edits, expected_hash, actor?, reason?, group?}`.

        Applies exact replacements through the SDK `edit-file!`; the hash of the
        file as read is required and a mismatch writes nothing.
        """
        body: dict = {"path": path, "edits": list(edits), "expected_hash": expected_hash}
        if actor:
            body["actor"] = actor
        if reason:
            body["reason"] = reason
        if group:
            body["group"] = group
        return self.data("POST", "/api/author/edit", body=body)

    def types_check(self) -> Mapping[str, Any]:
        """`GET /types/check`: `types check` over the project's declared types."""
        return self.data("GET", "/types/check")

    def stores_health(self) -> Mapping[str, Any]:
        """`GET /stores/health`: the `stores health` envelope, untransformed."""
        return self.data("GET", "/stores/health")

    def catalog(self) -> Mapping[str, Any]:
        """`GET /api/catalog`: the SDK catalog, unwrapped from the `eval` envelope."""
        data = self.data("GET", "/api/catalog")
        return data.get("value") or data

    def db_summary(self) -> Mapping[str, Any]:
        """`GET /db/summary`: `(summary)` of the kernel DB, unwrapped."""
        data = self.data("GET", "/db/summary")
        return data.get("value") or data

    def plugins(self) -> Mapping[str, Any]:
        """`GET /api/plugins`: `plugins list`, the active and project-governed plugins."""
        return self.data("GET", "/api/plugins")

    def models(self) -> Mapping[str, Any]:
        """`GET /api/models`: `models list` over the project's models."""
        return self.data("GET", "/api/models")

    def models_show(self, name: str) -> Mapping[str, Any]:
        """`GET /api/models/show?name=NAME`: `models show NAME`."""
        return self.data("GET", "/api/models/show", query={"name": name})

    def models_check(self, name: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /api/models/check[?name=NAME]`: `models check [NAME]`."""
        return self.data("GET", "/api/models/check", query={"name": name})

    def doctor(self) -> Mapping[str, Any]:
        """`GET /doctor`: `kimun doctor`, the installation (its components and whether a
        project is there). The findings of the knowledge base are `check`."""
        return self.data("GET", "/doctor")

    def check(self, only: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /check[?only=…]`: `kimun check` with no name, the findings of the knowledge
        base by part (structure, backing, rules); `only` keeps one severity."""
        return self.data("GET", "/check", query={"only": only})

    def lint(self) -> Mapping[str, Any]:
        """`GET /lint`: the projection/lint view over the project's declarations."""
        return self.data("GET", "/lint")

    def detector_status(self) -> Mapping[str, Any]:
        """`GET /detector/status`: the resident mutation detector's snapshot."""
        return self.data("GET", "/detector/status")

    def graph_path(self, from_: str, to: str, relation: Optional[str] = None,
                   directed: bool = False) -> Mapping[str, Any]:
        """`GET /api/graph/path?from=A&to=B[&relation=R&directed=true]`: shortest path."""
        return self.data("GET", "/api/graph/path",
                         query={"from": from_, "to": to, "relation": relation,
                                "directed": "true" if directed else None})

    def graph_order(self, relation: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /api/graph/order[?relation=R]`: dependency layers of the graph."""
        return self.data("GET", "/api/graph/order", query={"relation": relation})

    def graph_components(self, relation: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /api/graph/components[?relation=R]`: connected components and isolated nodes."""
        return self.data("GET", "/api/graph/components", query={"relation": relation})

    def graph_similar(self, node: str, relation: Optional[str] = None,
                      limit: Optional[int] = None) -> Mapping[str, Any]:
        """`GET /api/graph/similar?node=ID[&relation=R&limit=N]`: nodes sharing targets."""
        return self.data("GET", "/api/graph/similar",
                         query={"node": node, "relation": relation, "limit": limit})

    def documents(self) -> Mapping[str, Any]:
        """`GET /graph`: `{documents, unavailable}`, the store-era document list.

        Kept because the route exists; on a project without a store it is empty, which is why
        `graph()` is not this.
        """
        return self.data("GET", "/graph")

    def ast(self, doc: str) -> Mapping[str, Any]:
        """`GET /ast?doc=PATH`: the neutral AST of one project document."""
        return self.data("GET", "/ast", query={"doc": doc})

    def extract(self, doc: str, model: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /extract?doc=PATH[&model=]`: the typed payload of one document.

        Without `model` the server falls back to the document's *linked projection*, which is a
        store-era link: on a project without a store it answers `docs/missing` (probed
        2026-12-13). Pass the model to make the answer independent of that link.
        """
        return self.data("GET", "/extract", query={"doc": doc, "model": model})

    def render(self, *, doc: Optional[str] = None, model: Optional[str] = None,
               data: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /render?doc=…|?model=…[&data=…]`: Markdown for a document or a payload."""
        return self.data("GET", "/render", query={"doc": doc, "model": model, "data": data})

    def eval_(self, code: str, write: bool = False) -> Mapping[str, Any]:
        """`POST /api/eval {code, write?}`: evaluate one S-expression (read-only by default)."""
        return self.data("POST", "/api/eval", body={"code": code, "write?": bool(write)})

    def query(self, query: str) -> Mapping[str, Any]:
        """`POST /db/query {query}`: read-only S-expression/Datalog evaluation."""
        return self.data("POST", "/db/query", body={"query": query})

    def save(self, doc: str, payload: Optional[Mapping[str, Any]] = None,
             expected: Optional[str] = None) -> Mapping[str, Any]:
        """`POST /save {doc, payload, expected?}`: write one projection-backed document.

        `doc` is the id `/graph` gives (the path inside the project); one that leaves the
        project is `serve/path-outside-project`. Over an existing document `expected`, its
        `version` in `/graph`, is required (`serve/stale` without it or with an old one). The
        payload is required: `{doc}` alone is `serve/bad-body`.
        """
        if not isinstance(payload, Mapping):
            raise ValueError("save needs a payload mapping: the route rejects a bare {doc}")
        body: dict = {"doc": doc, "payload": dict(payload)}
        if expected:
            body["expected"] = expected
        return self.data("POST", "/save", body=body)

    def apply_changes(self, changes: Sequence[Mapping[str, Any]]) -> Mapping[str, Any]:
        """`POST /save {changes: [{id, action, model?, payload, expected?}]}`: the batch form.

        Each `action` is `create` or `update`; the server writes them atomically through
        `(write-projection! …)`. Same `id` and `expected` rules as `save`.
        """
        batch = [dict(change) for change in changes]
        for change in batch:
            if change.get("action") not in ("create", "update"):
                raise ValueError(f"action must be create or update, got {change.get('action')!r}")
        return self.data("POST", "/save", body={"changes": batch})


def _parse(payload: str) -> Optional[Mapping[str, Any]]:
    try:
        value = json.loads(payload)
    except json.JSONDecodeError:
        return None
    return value if isinstance(value, dict) else None


def client(base_url: str = DEFAULT_BASE_URL, token: Optional[str] = None,
           timeout: float = DEFAULT_TIMEOUT) -> Client:
    """A `Client` for the `kimun serve` at `base_url`."""
    return Client(base_url=base_url, token=token, timeout=timeout)
