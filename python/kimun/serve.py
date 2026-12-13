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
from typing import Any, Mapping, Optional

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
        """`GET /schema`: the project's declared types and their shapes."""
        return self.data("GET", "/schema")

    def graph(self) -> Mapping[str, Any]:
        """`GET /graph`: the declared graph of the project."""
        return self.data("GET", "/graph")

    def ast(self, doc: str) -> Mapping[str, Any]:
        """`GET /ast?doc=PATH`: the neutral AST of one project document."""
        return self.data("GET", "/ast", query={"doc": doc})

    def extract(self, doc: str, model: Optional[str] = None) -> Mapping[str, Any]:
        """`GET /extract?doc=PATH[&model=]`: the typed payload of one document."""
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

    def save(self, doc: str) -> Mapping[str, Any]:
        """`POST /save {doc}`: write one document through the server."""
        return self.data("POST", "/save", body={"doc": doc})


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
