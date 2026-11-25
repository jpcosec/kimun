"""Read-only HTTP bridge server exposing kimun MCP data to kimun-web."""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, urlparse

if __package__ in (None, ""):  # pragma: no cover - direct script invocation fallback
    sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
    from bridge.mcp_client import KimunMcpClient, McpClientError
    from bridge.path_guard import (
        PathConfinementError,
        classify_file_kind,
        normalize_rel_path,
        resolve_safe_path,
    )
else:
    from .mcp_client import KimunMcpClient, McpClientError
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

    def _reject_read_only(self) -> None:
        self.send_response(HTTPStatus.METHOD_NOT_ALLOWED)
        body = json.dumps(
            {
                "ok": False,
                "error": {
                    "type": "http/method-not-allowed",
                    "message": "Bridge is read-only; only GET is allowed",
                },
            }
        ).encode("utf-8")
        self.send_header("Allow", "GET, OPTIONS")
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
        self.send_header("Allow", "GET, OPTIONS")
        self.send_header("Content-Length", "0")
        if cors_origin is not None:
            self.send_header("Access-Control-Allow-Origin", cors_origin)
            self.send_header("Vary", "Origin")
            self.send_header("Access-Control-Allow-Methods", "GET, OPTIONS")
            self.send_header("Access-Control-Allow-Headers", "Content-Type, Accept")
        self.end_headers()

    def do_POST(self) -> None:
        self._reject_read_only()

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
            elif route == "/api/files":
                self._handle_files()
            elif route == "/api/file":
                self._handle_file(params)
            elif route == "/api/anchors":
                self._handle_anchors(params)
            elif route == "/api/preview":
                self._handle_preview(params)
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
                "mcp_pid": self.server.mcp_client.pid,
            },
        )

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

        safe_path = resolve_safe_path(self.server.project_root, raw_path, must_be_file=True)
        norm_path = normalize_rel_path(raw_path)

        try:
            content = safe_path.read_text(encoding="utf-8")
        except UnicodeDecodeError as exc:
            raise ValueError(f"File is not valid UTF-8 text: {norm_path}") from exc
        except IsADirectoryError as exc:
            raise PathConfinementError(f"Directory is not a readable file: {norm_path!r}") from exc
        except PermissionError as exc:
            raise PathConfinementError(f"File is not readable: {norm_path!r}") from exc

        self._send_json(
            HTTPStatus.OK,
            {
                "ok": True,
                "path": norm_path,
                "kind": classify_file_kind(norm_path),
                "content": content,
                "line_count": len(content.splitlines()),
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
    """Threaded HTTP server holding a persistent `KimunMcpClient`."""

    allow_reuse_address = True
    daemon_threads = True

    def __init__(
        self,
        server_address: tuple[str, int],
        project_root: Path,
        mcp_client: KimunMcpClient,
        *,
        owns_client: bool = True,
        quiet: bool = True,
    ) -> None:
        self.project_root = project_root
        self.mcp_client = mcp_client
        self._owns_client = owns_client
        self.quiet = quiet
        super().__init__(server_address, BridgeHandler)

    def server_close(self) -> None:
        try:
            super().server_close()
        finally:
            if self._owns_client:
                self.mcp_client.close()


def create_server(
    project_root: str | os.PathLike[str],
    host: str = "127.0.0.1",
    port: int = 0,
    mcp_client: KimunMcpClient | None = None,
    *,
    quiet: bool = True,
) -> KimunBridgeServer:
    """Create a read-only bridge HTTP server bound to `host:port`."""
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
            quiet=quiet,
        )
    except Exception:
        if owns_client:
            client.close()
        raise


def main(argv: list[str] | None = None) -> int:
    """CLI entrypoint for launching the read-only kimun-web HTTP bridge."""
    parser = argparse.ArgumentParser(description="Read-only HTTP/MCP bridge for kimun-web")
    parser.add_argument("--root", default=".", help="Kimun project root directory (default: .)")
    parser.add_argument("--host", default="127.0.0.1", help="Bind host (default: 127.0.0.1)")
    parser.add_argument("--port", type=int, default=8788, help="Bind port (default: 8788)")
    parser.add_argument("--verbose", action="store_true", help="Log HTTP requests to stderr")
    args = parser.parse_args(argv)

    server = create_server(args.root, host=args.host, port=args.port, quiet=not args.verbose)
    bound_host, bound_port = server.server_address[:2]
    print(
        f"kimun-web bridge listening on http://{bound_host}:{bound_port} "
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
