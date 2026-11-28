"""Read-only HTTP bridge server exposing kimun MCP data to kimun-web."""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import threading
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, urlparse

if __package__ in (None, ""):  # pragma: no cover - direct script invocation fallback
    sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
    from bridge.mcp_client import KimunMcpClient, KimunReplClient, McpClientError
    from bridge.path_guard import (
        PathConfinementError,
        classify_file_kind,
        normalize_rel_path,
        resolve_safe_path,
    )
else:
    from .mcp_client import KimunMcpClient, KimunReplClient, McpClientError
    from .path_guard import (
        PathConfinementError,
        classify_file_kind,
        normalize_rel_path,
        resolve_safe_path,
    )


_LOOPBACK_ORIGIN_RE = re.compile(r"^https?://(127\.0\.0\.1|localhost)(:\d+)?$")


def _loopback_cors_origin(origin_header: str | None) -> str | None:
    if not origin_header:
        return None
    origin = origin_header.strip()
    if _LOOPBACK_ORIGIN_RE.match(origin):
        return origin
    return None


def _strip_leading_dot_slash(path: str) -> str:
    cleaned = path
    while cleaned.startswith("./"):
        cleaned = cleaned[2:]
    return cleaned


def _edn_str(value: str) -> str:
    escaped = (
        value.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t")
    )
    return f'"{escaped}"'


def _to_edn(value: Any) -> str:
    if value is None:
        return "nil"
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, (int, float)):
        return str(value)
    if isinstance(value, str):
        return _edn_str(value)
    if isinstance(value, list):
        return "[" + " ".join(_to_edn(item) for item in value) + "]"
    if isinstance(value, dict):
        pairs = []
        for k, v in value.items():
            key_s = k if isinstance(k, str) and k.startswith(":") else f":{k}"
            pairs.append(f"{key_s} {_to_edn(v)}")
        return "{" + " ".join(pairs) + "}"
    return _edn_str(str(value))


_VIEW_SPEC_KEYS = ("focus", "depth", "direction", "relations", "types", "query", "hierarchy", "limit", "edges")


def _write_opts(body: dict[str, Any]) -> dict[str, Any]:
    """S-expression write options from a JSON body: optional `expected_hash`
    (the `content-hash` read earlier) becomes `:expected-hash`, and optional
    `base` (the text read earlier, possibly empty) becomes `:base`, so a stale
    save is merged over the current file instead of refused."""
    opts: dict[str, Any] = {}
    expected = body.get("expected_hash")
    if expected is not None:
        if not isinstance(expected, str) or expected.strip() == "":
            raise ValueError("Field `expected_hash` must be a non-empty string when present")
        opts["expected-hash"] = expected.strip()
    base = body.get("base")
    if base is not None:
        if not isinstance(base, str):
            raise ValueError("Field `base` must be a string when present")
        opts["base"] = base
    return opts


def resolve_author(project_root: Path) -> str:
    """The author of what the bridge writes (principle 6: every entry says who
    wrote it): env `KIMUN_AUTHOR`, else `git config user.name` of the project
    root, else `"kimun-web"`."""
    env_author = (os.environ.get("KIMUN_AUTHOR") or "").strip()
    if env_author:
        return env_author
    try:
        out = subprocess.run(
            ["git", "-C", str(project_root), "config", "user.name"],
            capture_output=True,
            text=True,
            timeout=5,
            check=False,
        )
        name = out.stdout.strip() if out.returncode == 0 else ""
    except (OSError, subprocess.SubprocessError):
        name = ""
    return name or "kimun-web"


def _anchor_matches_path(item: Any, target_rel: str) -> bool:
    if not isinstance(item, dict):
        return False
    anchor = item.get("anchor")
    if not isinstance(anchor, dict):
        return False
    raw_path = anchor.get("path")
    if not isinstance(raw_path, str):
        return False
    return _strip_leading_dot_slash(raw_path) == target_rel


class BridgeHandler(BaseHTTPRequestHandler):
    """HTTP request handler serving read-only `/api/*` endpoints."""

    protocol_version = "HTTP/1.1"
    server: KimunBridgeServer  # type: ignore[assignment]

    def log_message(self, format: str, *args: Any) -> None:  # noqa: A002
        if getattr(self.server, "quiet", True):
            return
        super().log_message(format, *args)

    def _send_cors_headers(self) -> None:
        origin = _loopback_cors_origin(self.headers.get("Origin"))
        if origin is not None:
            self.send_header("Access-Control-Allow-Origin", origin)
            self.send_header("Vary", "Origin")

    def _send_json(self, status: int, payload: dict[str, Any]) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self._send_cors_headers()
        self.end_headers()
        self.wfile.write(body)

    def _send_error_json(
        self,
        status: int,
        err_type: str,
        message: str,
        data: dict[str, Any] | None = None,
    ) -> None:
        err: dict[str, Any] = {"type": err_type, "message": message}
        if data:
            err["data"] = data
        self._send_json(status, {"ok": False, "error": err})

    def _send_cli_failure(self, envelope: dict[str, Any]) -> None:
        err = envelope.get("error")
        if isinstance(err, dict):
            self._send_json(HTTPStatus.BAD_GATEWAY, {"ok": False, "error": err})
            return
        self._send_error_json(
            HTTPStatus.BAD_GATEWAY,
            "mcp/cli-error",
            "kimun command failed",
            {"envelope": envelope},
        )

    def _allow_header(self) -> str:
        return "GET, POST, OPTIONS" if getattr(self.server, "writable", False) else "GET, OPTIONS"

    def _reject_read_only(self) -> None:
        self.send_response(HTTPStatus.METHOD_NOT_ALLOWED)
        body = json.dumps(
            {
                "ok": False,
                "error": {
                    "type": "http/method-not-allowed",
                    "message": "Method is not allowed for this route",
                },
            }
        ).encode("utf-8")
        self.send_header("Allow", self._allow_header())
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self._send_cors_headers()
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self) -> None:
        raw_origin = self.headers.get("Origin")
        cors_origin = _loopback_cors_origin(raw_origin)
        if raw_origin is not None and cors_origin is None:
            self._send_error_json(
                HTTPStatus.FORBIDDEN,
                "cors/forbidden",
                "CORS preflight rejected for non-loopback origin",
            )
            return
        self.send_response(HTTPStatus.NO_CONTENT)
        allow = self._allow_header()
        self.send_header("Allow", allow)
        self.send_header("Content-Length", "0")
        if cors_origin is not None:
            self.send_header("Access-Control-Allow-Origin", cors_origin)
            self.send_header("Vary", "Origin")
            self.send_header("Access-Control-Allow-Methods", allow)
            self.send_header("Access-Control-Allow-Headers", "Content-Type, Accept")
        self.end_headers()

    def _read_json_body(self) -> dict[str, Any]:
        raw_len = self.headers.get("Content-Length")
        try:
            length = int(raw_len) if raw_len is not None else 0
        except ValueError as exc:
            raise ValueError("Invalid Content-Length header") from exc
        if length < 0 or length > 8 * 1024 * 1024:
            raise ValueError("Request body size out of bounds")
        raw = self.rfile.read(length) if length > 0 else b""
        if not raw:
            return {}
        try:
            data = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError) as exc:
            raise ValueError(f"Invalid JSON request body: {exc}") from exc
        if not isinstance(data, dict):
            raise ValueError("JSON request body must be an object")
        return data

    def do_POST(self) -> None:
        parsed = urlparse(self.path)
        route = parsed.path
        if route not in ("/api/eval", "/api/view", "/api/view/export", "/api/view/check", "/api/author/save",
                         "/api/author/declare", "/api/reanchor"):
            self._reject_read_only()
            return

        try:
            body = self._read_json_body()
            if route == "/api/eval":
                self._handle_eval(body)
            elif route == "/api/view":
                self._handle_view(body)
            elif route == "/api/view/export":
                self._handle_view_export(body)
            elif route == "/api/view/check":
                self._handle_view_check(body)
            elif route == "/api/author/save":
                self._handle_author_save(body)
            elif route == "/api/author/declare":
                self._handle_author_declare(body)
            elif route == "/api/reanchor":
                self._handle_reanchor(body)
        except PathConfinementError as exc:
            self._send_error_json(HTTPStatus.FORBIDDEN, "path/forbidden", str(exc))
        except PermissionError as exc:
            self._send_error_json(HTTPStatus.FORBIDDEN, "bridge/read-only", str(exc))
        except McpClientError as exc:
            self._send_error_json(HTTPStatus.BAD_GATEWAY, "mcp/error", str(exc))
        except ValueError as exc:
            self._send_error_json(HTTPStatus.BAD_REQUEST, "http/bad-request", str(exc))

    def do_PUT(self) -> None:
        self._reject_read_only()

    def do_PATCH(self) -> None:
        self._reject_read_only()

    def do_DELETE(self) -> None:
        self._reject_read_only()

    def do_GET(self) -> None:
        parsed = urlparse(self.path)
        route = parsed.path
        params = parse_qs(parsed.query, keep_blank_values=True)

        try:
            if route == "/api/health":
                self._handle_health()
            elif route == "/api/catalog":
                self._handle_catalog()
            elif route == "/api/files":
                self._handle_files()
            elif route == "/api/file":
                self._handle_file(params)
            elif route == "/api/anchors":
                self._handle_anchors(params)
            elif route == "/api/preview":
                self._handle_preview(params)
            elif route == "/api/graph":
                self._handle_graph(params)
            elif route == "/api/resolve":
                self._handle_resolve(params)
            elif route == "/api/views":
                self._handle_views()
            elif route == "/api/notations":
                self._handle_notations()
            elif route == "/api/view/export":
                self._handle_view_export(
                    {"view": self._single_param(params, "view"), "notation": self._single_param(params, "notation")}
                )
            elif route == "/api/types":
                self._handle_types()
            elif route == "/api/plugins":
                self._handle_plugins()
            elif route == "/api/author/document":
                self._handle_author_document(params)
            elif route == "/api/certainty":
                self._handle_certainty(params)
            elif route == "/api/consequences":
                self._handle_consequences(params)
            else:
                self._send_error_json(
                    HTTPStatus.NOT_FOUND,
                    "http/not-found",
                    f"Unknown endpoint: {route}",
                )
        except PathConfinementError as exc:
            self._send_error_json(HTTPStatus.FORBIDDEN, "path/forbidden", str(exc))
        except FileNotFoundError as exc:
            self._send_error_json(HTTPStatus.NOT_FOUND, "file/not-found", str(exc))
        except McpClientError as exc:
            self._send_error_json(HTTPStatus.BAD_GATEWAY, "mcp/error", str(exc))
        except ValueError as exc:
            self._send_error_json(HTTPStatus.BAD_REQUEST, "http/bad-request", str(exc))

    def _single_param(self, params: dict[str, list[str]], name: str) -> str | None:
        values = params.get(name)
        if values is None:
            return None
        if len(values) > 1:
            raise ValueError(f"Duplicate query parameter: {name}")
        return values[0]

    def _handle_health(self) -> None:
        self._send_json(
            HTTPStatus.OK,
            {
                "ok": True,
                "root": str(self.server.project_root),
                "writable": self.server.writable,
                "mcp_pid": self.server.mcp_client.pid,
                "repl_pid": self.server.repl_pid,
            },
        )

    def _send_envelope(self, envelope: dict[str, Any], *, error_status: int = HTTPStatus.BAD_GATEWAY) -> None:
        if not envelope.get("ok"):
            err = envelope.get("error")
            if isinstance(err, dict):
                status = HTTPStatus.UNPROCESSABLE_ENTITY if envelope.get("exit") in (1, 3, 6) else error_status
                if envelope.get("exit") == 6:
                    status = HTTPStatus.BAD_REQUEST
                elif str(err.get("type") or "") == "authoring/conflict":
                    status = HTTPStatus.CONFLICT
                elif envelope.get("exit") == 3:
                    err_type = str(err.get("type") or "")
                    if err_type == "eval/read-only":
                        status = HTTPStatus.FORBIDDEN
                self._send_json(status, {"ok": False, "error": err})
                return
            self._send_cli_failure(envelope)
            return
        self._send_json(HTTPStatus.OK, {"ok": True, "data": envelope.get("data") or {}})

    def _handle_catalog(self) -> None:
        envelope = self.server.get_repl_client().eval("(sdk-catalog)")
        self._send_envelope(envelope)

    def _handle_eval(self, body: dict[str, Any]) -> None:
        code = body.get("code")
        if not isinstance(code, str) or code.strip() == "":
            raise ValueError("Missing required non-empty string field: code")
        write = bool(body.get("write", False))
        if write and not self.server.writable:
            raise PermissionError("Bridge is running in read-only mode; write eval is disabled")
        if write:
            envelope = self.server.get_repl_client().eval(code)
            self._send_envelope(envelope)
            return

        # Read-only eval runs through MCP's --read-only tool or a read-only REPL.
        envelope = self.server.mcp_client.call_tool("kimun_eval", {"code": code})
        self._send_envelope(envelope)

    def _handle_graph(self, params: dict[str, list[str]]) -> None:
        relation = self._single_param(params, "relation")
        kind = self._single_param(params, "kind")
        limit_raw = self._single_param(params, "limit")
        opts: dict[str, Any] = {}
        if relation:
            opts["relation"] = relation
        if kind:
            opts["kind"] = kind
        if limit_raw is not None:
            try:
                opts["limit"] = max(1, int(limit_raw))
            except ValueError as exc:
                raise ValueError("Query parameter `limit` must be a positive integer") from exc
        expr = f"(graph-data {_to_edn(opts)})"
        envelope = self.server.get_repl_client().eval(expr)
        self._send_envelope(envelope)

    def _handle_resolve(self, params: dict[str, list[str]]) -> None:
        ref = self._single_param(params, "ref")
        if ref is None or ref.strip() == "":
            raise ValueError("Missing required query parameter: ref")
        envelope = self.server.get_repl_client().eval(f"(resolve-ref {_edn_str(ref)})")
        err = envelope.get("error")
        if not envelope.get("ok") and isinstance(err, dict) and err.get("type") == "ref/unknown":
            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": err})
            return
        if not envelope.get("ok") and isinstance(err, dict) and err.get("type") == "ref/invalid":
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": err})
            return
        self._send_envelope(envelope)

    def _send_view_envelope(self, envelope: dict[str, Any]) -> None:
        err = envelope.get("error")
        err_type = err.get("type") if isinstance(err, dict) else None
        if not envelope.get("ok") and err_type in ("view/unknown", "ref/unknown", "notation/unknown"):
            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": err})
            return
        if not envelope.get("ok") and err_type in ("view/invalid", "ref/invalid", "notation/invalid"):
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": err})
            return
        self._send_envelope(envelope)

    def _view_arg(self, name: Any, spec: Any) -> str | None:
        """The EDN argument of a view: a declared view `name` or a `spec`
        object. Answers 400 `view/invalid` and returns None when both are
        given; raises ValueError on a malformed one."""
        if name is not None and spec is not None:
            self._send_error_json(HTTPStatus.BAD_REQUEST, "view/invalid", "Body needs `spec` or `view`, not both")
            return None
        if name is not None:
            if not isinstance(name, str) or name.strip() == "":
                raise ValueError("Field `view` must be a non-empty string")
            return _edn_str(name)
        if isinstance(spec, dict):
            fields = []
            for key, value in spec.items():
                if key not in _VIEW_SPEC_KEYS:
                    raise ValueError(f"Unknown view spec field: {key}")
                scalar = isinstance(value, (str, int, float))
                strings = isinstance(value, list) and all(isinstance(v, str) for v in value)
                if not (scalar or strings):
                    raise ValueError(f"View spec field `{key}` must be a string, a number or a list of strings")
                if key == "direction" and value in ("out", "in", "both"):
                    fields.append(f":direction :{value}")
                elif key == "query" and not isinstance(value, str):
                    raise ValueError("Field `spec.query` must be the EDN text of a Datalog query")
                else:
                    fields.append(f":{key} {_to_edn(value)}")
            return "{" + " ".join(fields) + "}"
        raise ValueError("Body needs `spec` (an object) or `view` (a declared view name)")

    def _handle_view(self, body: dict[str, Any]) -> None:
        """`{spec: {...}}` or `{view: name}` -> `(view-data ...)`; with a
        `notation` (a string) -> `(render-view ... notation)`, the drawing of
        the notation contract §11. A Datalog `query` travels as EDN text and
        is read by kimun, never evaluated."""
        notation = body.get("notation")
        if notation is not None and (not isinstance(notation, str) or notation.strip() == ""):
            raise ValueError("Field `notation` must be a non-empty string")
        arg = self._view_arg(body.get("view"), body.get("spec"))
        if arg is None:
            return
        if notation is None:
            expr = f"(view-data {arg})"
        else:
            expr = f"(render-view {arg} {_edn_str(notation)})"
        self._send_view_envelope(self.server.get_repl_client().eval(expr))

    def _export_check(self, body: dict[str, Any]) -> dict[str, Any] | None:
        """The envelope of `(export-check view notation)` for a `{spec|view,
        notation}` body, or None when `_view_arg` already answered."""
        notation = body.get("notation")
        if not isinstance(notation, str) or notation.strip() == "":
            raise ValueError("Field `notation` must be a non-empty string")
        arg = self._view_arg(body.get("view"), body.get("spec"))
        if arg is None:
            return None
        return self.server.get_repl_client().eval(f"(export-check {arg} {_edn_str(notation)})")

    def _handle_view_export(self, body: dict[str, Any]) -> None:
        """`GET /api/view/export?view=NAME&notation=ID` or `POST {spec|view,
        notation}` -> `(export-check ...)`: the specIR spec YAML as
        `text/yaml`, with what the way back lost counted in the header
        `X-Kimun-Lost: <nodes>,<edges>` (docs/v2/principios.md, principle 2).
        Errors keep the JSON envelope (`export/unsupported` is 422)."""
        envelope = self._export_check(body)
        if envelope is None:
            return
        value = (envelope.get("data") or {}).get("value") if envelope.get("ok") else None
        if not isinstance(value, dict) or not isinstance(value.get("yaml"), str):
            self._send_view_envelope(envelope)
            return
        lost = (value.get("projection") or {}).get("lost") or {}
        payload = value["yaml"].encode("utf-8")
        self.send_response(HTTPStatus.OK)
        self.send_header("Content-Type", "text/yaml; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Kimun-Lost", f"{len(lost.get('nodes') or [])},{len(lost.get('edges') or [])}")
        self.send_header("Access-Control-Expose-Headers", "X-Kimun-Lost")
        self._send_cors_headers()
        self.end_headers()
        self.wfile.write(payload)

    def _handle_view_check(self, body: dict[str, Any]) -> None:
        """`POST /api/view/check {spec|view, notation}` -> `(export-check
        ...)` as JSON: `{yaml, projection: {rules, conserves, check, lost:
        {nodes, edges}}}`."""
        envelope = self._export_check(body)
        if envelope is not None:
            self._send_view_envelope(envelope)

    def _handle_views(self) -> None:
        self._send_envelope(self.server.get_repl_client().eval("(views)"))

    def _handle_notations(self) -> None:
        self._send_envelope(self.server.get_repl_client().eval("(notations)"))

    def _handle_types(self) -> None:
        envelope = self.server.get_repl_client().eval("(type-report)")
        self._send_envelope(envelope)

    def _handle_plugins(self) -> None:
        envelope = self.server.mcp_client.call_tool("kimun_plugins_list", {})
        self._send_envelope(envelope)

    def _handle_author_document(self, params: dict[str, list[str]]) -> None:
        raw_path = self._single_param(params, "path")
        if raw_path is None or raw_path == "":
            raise ValueError("Missing required query parameter: path")
        resolve_safe_path(self.server.project_root, raw_path, must_be_file=True)
        norm_path = normalize_rel_path(raw_path)
        envelope = self.server.get_repl_client().eval(f"(decompose-doc {_edn_str(norm_path)})")
        self._send_envelope(envelope)

    def _handle_author_save(self, body: dict[str, Any]) -> None:
        if not self.server.writable:
            raise PermissionError("Bridge is running in read-only mode; authoring save is disabled")
        raw_path = body.get("path")
        if not isinstance(raw_path, str) or raw_path.strip() == "":
            raise ValueError("Missing required field: path")
        resolve_safe_path(self.server.project_root, raw_path, must_be_file=False)
        norm_path = normalize_rel_path(raw_path)
        blocks = body.get("blocks")
        content = body.get("content")
        opts = _write_opts(body)
        # One SDK call per body; both answer {:path :written :document}.
        if isinstance(content, str):
            expr = f"(write-file! {_edn_str(norm_path)} {_edn_str(content)} {_to_edn(opts)})"
        elif isinstance(blocks, list):
            clean_blocks = [{"content": str(b.get("content", b.get("text", "")))} for b in blocks if isinstance(b, dict)]
            expr = f"(save-blocks! {_edn_str(norm_path)} {_to_edn(clean_blocks)} {_to_edn(opts)})"
        else:
            raise ValueError("Expected `blocks` list or `content` string")
        envelope = self.server.get_repl_client().eval(expr)
        self._send_envelope(envelope)

    def _handle_author_declare(self, body: dict[str, Any]) -> None:
        if not self.server.writable:
            raise PermissionError("Bridge is running in read-only mode; declare-add is disabled")
        to_path = body.get("to")
        form = body.get("form")
        context = body.get("context")
        if not isinstance(to_path, str) or to_path.strip() == "":
            raise ValueError("Missing required field: to")
        if not isinstance(form, str) or form.strip() == "":
            raise ValueError("Missing required field: form")
        resolve_safe_path(self.server.project_root, to_path, must_be_file=False)
        norm_to = normalize_rel_path(to_path)
        opts = _write_opts(body)
        if isinstance(context, str) and context.strip():
            opts["context"] = context.strip()
        opts["by"] = self.server.author
        expr = f"(declare-add! {_edn_str(norm_to)} {_edn_str(form)} {_to_edn(opts)})"
        envelope = self.server.get_repl_client().eval(expr)
        self._send_envelope(envelope)

    def _send_support_envelope(self, envelope: dict[str, Any]) -> None:
        """Sostén answers: `support/no-anchor` and `ref/unknown` are 404, any
        other `support/*` and `ref/invalid` 400; the rest as usual."""
        err = envelope.get("error")
        err_type = str(err.get("type") or "") if isinstance(err, dict) else ""
        if not envelope.get("ok") and err_type in ("support/no-anchor", "ref/unknown"):
            self._send_json(HTTPStatus.NOT_FOUND, {"ok": False, "error": err})
            return
        if not envelope.get("ok") and (err_type.startswith("support/") or err_type == "ref/invalid"):
            self._send_json(HTTPStatus.BAD_REQUEST, {"ok": False, "error": err})
            return
        self._send_envelope(envelope)

    def _handle_certainty(self, params: dict[str, list[str]]) -> None:
        """`GET /api/certainty` -> `(certainty)`, `{ref: state}` of every node
        with supports; `?ref=R` -> `(certainty R)`, `{ref, state, supports:
        [{ref, status}]}`, or 404 `support/no-supports` when R has none."""
        ref = self._single_param(params, "ref")
        if ref is None:
            self._send_support_envelope(self.server.get_repl_client().eval("(certainty)"))
            return
        if ref.strip() == "":
            raise ValueError("Query parameter `ref` cannot be empty")
        envelope = self.server.get_repl_client().eval(f"(certainty {_edn_str(ref)})")
        if envelope.get("ok") and (envelope.get("data") or {}).get("value") is None:
            self._send_error_json(
                HTTPStatus.NOT_FOUND,
                "support/no-supports",
                f"{ref} stands on no anchor: it has no certainty to measure",
                {"ref": ref},
            )
            return
        self._send_support_envelope(envelope)

    def _handle_consequences(self, params: dict[str, list[str]]) -> None:
        """`GET /api/consequences[?ref=R]` -> `(consequences [R])`: `[{from,
        state, reaches}]` from every node that is not firm (or only from R)."""
        ref = self._single_param(params, "ref")
        if ref is not None and ref.strip() == "":
            raise ValueError("Query parameter `ref` cannot be empty")
        expr = "(consequences)" if ref is None else f"(consequences {_edn_str(ref)})"
        self._send_support_envelope(self.server.get_repl_client().eval(expr))

    def _handle_reanchor(self, body: dict[str, Any]) -> None:
        """`POST /api/reanchor {node, at, reason, to?, old?}` -> `(reanchor!
        ...)` signed by the bridge author: the declare-add! answer plus
        `replaces`."""
        if not self.server.writable:
            raise PermissionError("Bridge is running in read-only mode; reanchor is disabled")
        opts: dict[str, Any] = {}
        for key in ("node", "at"):
            value = body.get(key)
            if not isinstance(value, str) or value.strip() == "":
                raise ValueError(f"Missing required field: {key}")
            opts[key] = value
        reason = body.get("reason")
        if reason is not None and not isinstance(reason, str):
            raise ValueError("Field `reason` must be a string")
        opts["reason"] = reason
        to_path = body.get("to")
        if to_path is not None:
            if not isinstance(to_path, str) or to_path.strip() == "":
                raise ValueError("Field `to` must be a non-empty string when present")
            resolve_safe_path(self.server.project_root, to_path, must_be_file=False)
            opts["to"] = normalize_rel_path(to_path)
        old = body.get("old")
        if old is not None:
            if not isinstance(old, str) or old.strip() == "":
                raise ValueError("Field `old` must be a non-empty string when present")
            opts["old"] = old
        opts["by"] = self.server.author
        envelope = self.server.get_repl_client().eval(f"(reanchor! {_to_edn(opts)})")
        self._send_support_envelope(envelope)

    def _handle_files(self) -> None:
        envelope = self.server.mcp_client.call_tool("kimun_declare_members", {"pattern": "**/*"})
        if not envelope.get("ok"):
            self._send_cli_failure(envelope)
            return

        members = (envelope.get("data") or {}).get("members", [])
        files: list[dict[str, str]] = []
        for rel in members:
            if not isinstance(rel, str):
                continue
            try:
                resolve_safe_path(self.server.project_root, rel, must_be_file=True)
                norm = normalize_rel_path(rel)
            except (PathConfinementError, OSError):
                continue
            files.append({"path": norm, "kind": classify_file_kind(norm)})

        self._send_json(HTTPStatus.OK, {"ok": True, "files": files})

    def _handle_file(self, params: dict[str, list[str]]) -> None:
        raw_path = self._single_param(params, "path")
        if raw_path is None or raw_path == "":
            raise ValueError("Missing required query parameter: path")

        resolve_safe_path(self.server.project_root, raw_path, must_be_file=True)
        norm_path = normalize_rel_path(raw_path)

        # The file is read by kimun's `read-file`, not by the bridge.
        envelope = self.server.get_repl_client().eval(f"(read-file {_edn_str(norm_path)})")
        if not envelope.get("ok"):
            self._send_envelope(envelope)
            return
        value = (envelope.get("data") or {}).get("value") or {}
        self._send_json(
            HTTPStatus.OK,
            {
                "ok": True,
                "path": value.get("path", norm_path),
                "kind": value.get("kind", classify_file_kind(norm_path)),
                "content": value.get("content", ""),
                "line_count": value.get("line-count", 0),
            },
        )

    def _handle_anchors(self, params: dict[str, list[str]]) -> None:
        raw_path = self._single_param(params, "path")
        filter_rel: str | None = None
        if raw_path is not None:
            if raw_path == "":
                raise ValueError("Query parameter `path` cannot be empty")
            resolve_safe_path(self.server.project_root, raw_path, must_be_file=False)
            filter_rel = normalize_rel_path(raw_path)

        since = self._single_param(params, "since")
        args: dict[str, Any] = {}
        if since is not None:
            if since.strip() == "":
                raise ValueError("Query parameter `since` cannot be empty")
            args["since"] = since

        envelope = self.server.mcp_client.call_tool("kimun_declare_anchors", args)
        if not envelope.get("ok"):
            self._send_cli_failure(envelope)
            return

        data = dict(envelope.get("data") or {})
        if filter_rel is not None:
            data["anchors"] = [
                item for item in data.get("anchors", []) if _anchor_matches_path(item, filter_rel)
            ]

        self._send_json(HTTPStatus.OK, {"ok": True, "data": data})

    def _handle_preview(self, params: dict[str, list[str]]) -> None:
        raw_path = self._single_param(params, "path")
        args: dict[str, Any] = {}
        if raw_path is not None:
            if raw_path == "":
                raise ValueError("Query parameter `path` cannot be empty")
            resolve_safe_path(self.server.project_root, raw_path, must_be_file=False)
            args["paths"] = [normalize_rel_path(raw_path)]

        envelope = self.server.mcp_client.call_tool("kimun_declare_preview", args)
        if not envelope.get("ok"):
            self._send_cli_failure(envelope)
            return

        self._send_json(HTTPStatus.OK, {"ok": True, "data": envelope.get("data") or {}})


class KimunBridgeServer(ThreadingHTTPServer):
    """Threaded HTTP server holding persistent MCP and lazy REPL clients."""

    allow_reuse_address = True
    daemon_threads = True

    def __init__(
        self,
        server_address: tuple[str, int],
        project_root: Path,
        mcp_client: KimunMcpClient,
        *,
        owns_client: bool = True,
        writable: bool = False,
        quiet: bool = True,
    ) -> None:
        self.project_root = project_root
        self.mcp_client = mcp_client
        self._owns_client = owns_client
        self.writable = writable
        self.quiet = quiet
        self.author = resolve_author(project_root)
        self._repl_lock = threading.Lock()
        self._repl_client: KimunReplClient | None = None
        super().__init__(server_address, BridgeHandler)

    @property
    def repl_pid(self) -> int | None:
        """PID of the persistent REPL subprocess when started, else `None`."""
        client = self._repl_client
        return client.pid if client is not None else None

    def get_repl_client(self) -> KimunReplClient:
        """Return persistent `KimunReplClient`, starting it lazily on first use."""
        with self._repl_lock:
            if self._repl_client is None:
                self._repl_client = KimunReplClient(
                    self.project_root,
                    read_only=not self.writable,
                )
            return self._repl_client

    def server_close(self) -> None:
        try:
            super().server_close()
        finally:
            if self._repl_client is not None:
                self._repl_client.close()
            if self._owns_client:
                self.mcp_client.close()


def create_server(
    project_root: str | os.PathLike[str],
    host: str = "127.0.0.1",
    port: int = 0,
    mcp_client: KimunMcpClient | None = None,
    *,
    writable: bool = False,
    quiet: bool = True,
) -> KimunBridgeServer:
    """Create the bridge HTTP server bound to `host:port`."""
    resolved_root = Path(os.path.realpath(os.fspath(project_root)))
    if not resolved_root.is_dir():
        raise ValueError(f"Project root is not an existing directory: {project_root!r}")

    owns_client = mcp_client is None
    client = mcp_client if mcp_client is not None else KimunMcpClient(resolved_root)
    try:
        return KimunBridgeServer(
            (host, port),
            resolved_root,
            client,
            owns_client=owns_client,
            writable=writable,
            quiet=quiet,
        )
    except Exception:
        if owns_client:
            client.close()
        raise


def main(argv: list[str] | None = None) -> int:
    """CLI entrypoint for launching the kimun-web HTTP bridge."""
    parser = argparse.ArgumentParser(description="HTTP/MCP/REPL bridge for kimun-web")
    parser.add_argument("--root", default=".", help="Kimun project root directory (default: .)")
    parser.add_argument("--host", default="127.0.0.1", help="Bind host (default: 127.0.0.1)")
    parser.add_argument("--port", type=int, default=8788, help="Bind port (default: 8788)")
    parser.add_argument("--read-only", action="store_true", help="Disable authoring/save/write eval POST routes")
    parser.add_argument("--verbose", action="store_true", help="Log HTTP requests to stderr")
    args = parser.parse_args(argv)

    writable = not args.read_only
    server = create_server(args.root, host=args.host, port=args.port, writable=writable, quiet=not args.verbose)
    bound_host, bound_port = server.server_address[:2]
    mode = "writable" if writable else "read-only"
    print(
        f"kimun-web bridge ({mode}) listening on http://{bound_host}:{bound_port} "
        f"(root={server.project_root}, mcp_pid={server.mcp_client.pid})",
        flush=True,
    )
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
