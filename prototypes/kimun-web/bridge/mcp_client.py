"""Thread-safe persistent JSON-RPC 2.0 client over `kimun mcp` stdio."""

from __future__ import annotations

import collections
import json
import os
import shutil
import subprocess
import threading
from pathlib import Path
from typing import Any, Mapping


class McpClientError(RuntimeError):
    """Raised on `kimun mcp` process, transport, or JSON-RPC protocol errors."""

    def __init__(self, message: str, *, code: int | None = None, data: Any = None) -> None:
        super().__init__(message)
        self.code = code
        self.data = data


def _pod_executable_name() -> str:
    return "pod-kimun-treesitter.exe" if os.name == "nt" else "pod-kimun-treesitter"


def _repo_root_from_module() -> Path:
    # prototypes/kimun-web/bridge/mcp_client.py -> parents[3] is repo root
    return Path(__file__).resolve().parents[3]


def _worktree_main_repo(candidate_repo: Path) -> Path | None:
    """If `candidate_repo/.git` is a worktree file, return the main repository root."""
    git_marker = candidate_repo / ".git"
    if not git_marker.is_file():
        return None
    try:
        content = git_marker.read_text(encoding="utf-8")
    except OSError:
        return None
    for line in content.splitlines():
        if line.startswith("gitdir:"):
            gitdir = Path(line.split(":", 1)[1].strip())
            if not gitdir.is_absolute():
                gitdir = (candidate_repo / gitdir).resolve()
            else:
                gitdir = gitdir.resolve()
            # Typically <main>/.git/worktrees/<name>
            for parent in gitdir.parents:
                if parent.name == ".git":
                    return parent.parent
    return None


def _discover_kimun_bin(
    kimun_bin: str | os.PathLike[str] | None,
    repo_root: Path,
    project_root: Path,
) -> str:
    if kimun_bin is not None:
        return os.fspath(kimun_bin)

    for candidate in (repo_root / "bin" / "kimun", project_root / "bin" / "kimun"):
        if candidate.is_file():
            return str(candidate)

    on_path = shutil.which("kimun")
    if on_path:
        return on_path

    raise McpClientError("Could not discover `kimun` executable; pass kimun_bin explicitly")


def _discover_kimun_pod(
    env: Mapping[str, str],
    repo_root: Path,
    project_root: Path,
    kimun_bin: str,
) -> str | None:
    if env.get("KIMUN_POD"):
        return None

    exe = _pod_executable_name()
    candidates: list[Path] = [
        repo_root / "pods" / "treesitter" / "target" / "release" / exe,
    ]
    bin_path = Path(kimun_bin)
    if len(bin_path.resolve().parents) >= 2:
        candidates.append(bin_path.resolve().parents[1] / "pods" / "treesitter" / "target" / "release" / exe)
    candidates.append(project_root / "pods" / "treesitter" / "target" / "release" / exe)

    main_repo = _worktree_main_repo(repo_root)
    if main_repo is not None:
        candidates.append(main_repo / "pods" / "treesitter" / "target" / "release" / exe)

    for candidate in candidates:
        if candidate.is_file():
            return str(candidate)
    return None


class KimunMcpClient:
    """Persistent thread-safe JSON-RPC 2.0 client backed by one `kimun mcp` process."""

    PROTOCOL_VERSION = "2024-11-05"

    def __init__(
        self,
        project_root: str | os.PathLike[str],
        kimun_bin: str | os.PathLike[str] | None = None,
        env: Mapping[str, str] | None = None,
    ) -> None:
        resolved_root = Path(os.path.realpath(os.fspath(project_root)))
        if not resolved_root.is_dir():
            raise McpClientError(f"Project root is not an existing directory: {project_root!r}")

        self.project_root = resolved_root
        repo_root = _repo_root_from_module()
        self._kimun_bin = _discover_kimun_bin(kimun_bin, repo_root, resolved_root)

        merged_env = os.environ.copy()
        if env:
            for key, value in env.items():
                merged_env[str(key)] = str(value)

        discovered_pod = _discover_kimun_pod(merged_env, repo_root, resolved_root, self._kimun_bin)
        if discovered_pod is not None:
            merged_env["KIMUN_POD"] = discovered_pod

        self._lock = threading.RLock()
        self._next_id = 0
        self._closed = False
        self._stderr_lines: collections.deque[str] = collections.deque(maxlen=200)

        try:
            self._proc = subprocess.Popen(
                [self._kimun_bin, "mcp"],
                cwd=str(self.project_root),
                env=merged_env,
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                encoding="utf-8",
                bufsize=1,
            )
        except OSError as exc:
            raise McpClientError(f"Failed to start `{self._kimun_bin} mcp`: {exc}") from exc

        self._stderr_thread = threading.Thread(
            target=self._drain_stderr,
            name="kimun-mcp-stderr",
            daemon=True,
        )
        self._stderr_thread.start()

        try:
            self._initialize()
        except Exception:
            self.close()
            raise

    @property
    def pid(self) -> int | None:
        """PID of the active `kimun mcp` subprocess, or `None` if stopped/closed."""
        proc = self._proc
        if proc is None or self._closed or proc.poll() is not None:
            return None
        return proc.pid

    def _drain_stderr(self) -> None:
        stderr = self._proc.stderr if self._proc is not None else None
        if stderr is None:
            return
        try:
            for line in stderr:
                self._stderr_lines.append(line.rstrip("\r\n"))
        except (OSError, ValueError):
            pass

    def _stderr_tail(self) -> str:
        if not self._stderr_lines:
            return ""
        return " | stderr: " + " / ".join(list(self._stderr_lines)[-10:])

    def _write_json_line(self, payload: dict[str, Any]) -> None:
        proc = self._proc
        if proc is None or proc.stdin is None:
            raise McpClientError("MCP process stdin is not available")
        try:
            proc.stdin.write(json.dumps(payload, separators=(",", ":")) + "\n")
            proc.stdin.flush()
        except (OSError, ValueError) as exc:
            raise McpClientError(f"Failed writing to `kimun mcp` stdin: {exc}{self._stderr_tail()}") from exc

    def _request(self, method: str, params: dict[str, Any] | None = None) -> Any:
        with self._lock:
            proc = self._proc
            if self._closed or proc is None:
                raise McpClientError("MCP client is closed")
            exit_code = proc.poll()
            if exit_code is not None:
                raise McpClientError(
                    f"`kimun mcp` exited unexpectedly with code {exit_code}{self._stderr_tail()}"
                )
            if proc.stdout is None:
                raise McpClientError("MCP process stdout is not available")

            self._next_id += 1
            req_id = self._next_id
            payload: dict[str, Any] = {"jsonrpc": "2.0", "id": req_id, "method": method}
            if params is not None:
                payload["params"] = params

            self._write_json_line(payload)

            line = proc.stdout.readline()
            if not line:
                rc = proc.poll()
                raise McpClientError(
                    f"Unexpected EOF from `kimun mcp` (exit={rc}){self._stderr_tail()}"
                )

            try:
                response = json.loads(line)
            except json.JSONDecodeError as exc:
                raise McpClientError(f"Invalid JSON-RPC response from `kimun mcp`: {exc}") from exc

            if not isinstance(response, dict):
                raise McpClientError(f"Expected JSON-RPC object, got {type(response).__name__}")
            if response.get("id") != req_id:
                raise McpClientError(
                    f"Mismatched JSON-RPC response id: expected {req_id}, got {response.get('id')!r}"
                )
            if "error" in response:
                err = response["error"] or {}
                code = err.get("code") if isinstance(err, dict) else None
                msg = err.get("message", "Unknown MCP protocol error") if isinstance(err, dict) else str(err)
                raise McpClientError(f"MCP error ({code}): {msg}", code=code, data=err)
            if "result" not in response:
                raise McpClientError("JSON-RPC response missing 'result' field")
            return response["result"]

    def _notify(self, method: str, params: dict[str, Any] | None = None) -> None:
        with self._lock:
            if self._closed or self._proc is None or self._proc.poll() is not None:
                raise McpClientError("MCP client is not running")
            payload: dict[str, Any] = {"jsonrpc": "2.0", "method": method}
            if params is not None:
                payload["params"] = params
            self._write_json_line(payload)

    def _initialize(self) -> None:
        self._request(
            "initialize",
            {
                "protocolVersion": self.PROTOCOL_VERSION,
                "capabilities": {},
                "clientInfo": {"name": "kimun-web-bridge", "version": "0.1.0"},
            },
        )
        self._notify("notifications/initialized")

    def call_tool(self, name: str, arguments: dict[str, Any] | None = None) -> dict[str, Any]:
        """Invoke an MCP tool and parse its inner CLI JSON envelope."""
        result = self._request("tools/call", {"name": name, "arguments": arguments or {}})
        if not isinstance(result, dict):
            raise McpClientError(f"Malformed tools/call result for {name!r}")

        content = result.get("content")
        if not isinstance(content, list) or not content:
            raise McpClientError(f"Missing tools/call content for {name!r}")

        first = content[0]
        if not isinstance(first, dict) or first.get("type") != "text" or not isinstance(first.get("text"), str):
            raise McpClientError(f"Expected text content block from tool {name!r}")

        try:
            envelope = json.loads(first["text"])
        except json.JSONDecodeError as exc:
            raise McpClientError(f"Invalid CLI JSON envelope from tool {name!r}: {exc}") from exc

        if not isinstance(envelope, dict):
            raise McpClientError(f"Expected CLI JSON envelope object from tool {name!r}")
        return envelope

    def close(self) -> None:
        """Close the persistent `kimun mcp` subprocess cleanly (idempotent)."""
        with self._lock:
            if self._closed:
                return
            self._closed = True
            proc = self._proc
            if proc is None:
                return

            if proc.stdin is not None:
                try:
                    proc.stdin.close()
                except OSError:
                    pass

            if proc.poll() is None:
                try:
                    proc.wait(timeout=3.0)
                except subprocess.TimeoutExpired:
                    proc.terminate()
                    try:
                        proc.wait(timeout=2.0)
                    except subprocess.TimeoutExpired:
                        proc.kill()
                        proc.wait(timeout=2.0)

            for stream in (proc.stdout, proc.stderr):
                if stream is not None:
                    try:
                        stream.close()
                    except OSError:
                        pass

            self._stderr_thread.join(timeout=1.0)

    def __enter__(self) -> KimunMcpClient:
        return self

    def __exit__(self, _exc_type: Any, _exc: Any, _tb: Any) -> None:
        self.close()


def _check_balanced_clj(code: str) -> str | None:
    """Return error description if Clojure delimiters or strings are unbalanced."""
    pairs = {"(": ")", "[": "]", "{": "}"}
    closing = {")", "]", "}"}
    stack: list[str] = []
    i = 0
    n = len(code)
    in_str = False
    while i < n:
        ch = code[i]
        if in_str:
            if ch == "\\":
                i += 2
                continue
            if ch == '"':
                in_str = False
            i += 1
            continue
        if ch == ";":
            while i < n and code[i] != "\n":
                i += 1
            continue
        if ch == "\\":
            i += 2
            continue
        if ch == '"':
            in_str = True
        elif ch in pairs:
            stack.append(pairs[ch])
        elif ch in closing:
            if not stack or stack[-1] != ch:
                return f"Unexpected closing delimiter `{ch}`"
            stack.pop()
        i += 1
    if in_str:
        return "Unterminated string literal"
    if stack:
        return f"Unclosed delimiter, expected `{stack[-1]}`"
    return None


class KimunReplClient:
    """Persistent thread-safe JSON-line S-expression client backed by `kimun repl`."""

    def __init__(
        self,
        project_root: str | os.PathLike[str],
        kimun_bin: str | os.PathLike[str] | None = None,
        env: Mapping[str, str] | None = None,
        *,
        read_only: bool = False,
    ) -> None:
        resolved_root = Path(os.path.realpath(os.fspath(project_root)))
        if not resolved_root.is_dir():
            raise McpClientError(f"Project root is not an existing directory: {project_root!r}")

        self.project_root = resolved_root
        repo_root = _repo_root_from_module()
        self._kimun_bin = _discover_kimun_bin(kimun_bin, repo_root, resolved_root)
        self._read_only = read_only

        merged_env = os.environ.copy()
        if env:
            for key, value in env.items():
                merged_env[str(key)] = str(value)

        discovered_pod = _discover_kimun_pod(merged_env, repo_root, resolved_root, self._kimun_bin)
        if discovered_pod is not None:
            merged_env["KIMUN_POD"] = discovered_pod
        self._env = merged_env

        self._lock = threading.RLock()
        self._closed = False
        self._proc: subprocess.Popen[str] | None = None
        self._stderr_lines: collections.deque[str] = collections.deque(maxlen=200)
        self._stderr_thread: threading.Thread | None = None
        self._spawn()

    def _spawn(self) -> None:
        args = [self._kimun_bin, "repl", "--format", "json"]
        if self._read_only:
            args.append("--read-only")
        try:
            self._proc = subprocess.Popen(
                args,
                cwd=str(self.project_root),
                env=self._env,
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                encoding="utf-8",
                bufsize=1,
            )
        except OSError as exc:
            raise McpClientError(f"Failed to start `{self._kimun_bin} repl`: {exc}") from exc

        self._stderr_lines.clear()
        self._stderr_thread = threading.Thread(
            target=self._drain_stderr,
            name="kimun-repl-stderr",
            daemon=True,
        )
        self._stderr_thread.start()

    @property
    def pid(self) -> int | None:
        """PID of the active `kimun repl` subprocess, or `None` if stopped/closed."""
        proc = self._proc
        if proc is None or self._closed or proc.poll() is not None:
            return None
        return proc.pid

    def _drain_stderr(self) -> None:
        stderr = self._proc.stderr if self._proc is not None else None
        if stderr is None:
            return
        try:
            for line in stderr:
                self._stderr_lines.append(line.rstrip("\r\n"))
        except (OSError, ValueError):
            pass

    def _stderr_tail(self) -> str:
        if not self._stderr_lines:
            return ""
        return " | stderr: " + " / ".join(list(self._stderr_lines)[-10:])

    def eval(self, code: str) -> dict[str, Any]:
        """Evaluate S-expression `code` in the persistent REPL and return its CLI envelope."""
        syntax_err = _check_balanced_clj(code)
        if syntax_err is not None:
            return {
                "ok": False,
                "command": "repl",
                "error": {"type": "session/syntax", "message": syntax_err, "data": {}},
                "exit": 3,
            }

        with self._lock:
            if self._closed:
                raise McpClientError("REPL client is closed")
            if self._proc is None or self._proc.poll() is not None:
                self._spawn()

            proc = self._proc
            if proc is None or proc.stdin is None or proc.stdout is None:
                raise McpClientError("REPL stdio pipes are not available")

            wrapped = f"(do\n{code}\n)\n"
            try:
                proc.stdin.write(wrapped)
                proc.stdin.flush()
            except (OSError, ValueError) as exc:
                raise McpClientError(f"Failed writing to `kimun repl` stdin: {exc}{self._stderr_tail()}") from exc

            line = proc.stdout.readline()
            if not line:
                rc = proc.poll()
                # If a parse error stopped the child, leave clean state for next call.
                self._proc = None
                raise McpClientError(
                    f"Unexpected EOF from `kimun repl` (exit={rc}){self._stderr_tail()}"
                )

            try:
                envelope = json.loads(line)
            except json.JSONDecodeError as exc:
                raise McpClientError(f"Invalid JSON envelope from `kimun repl`: {exc}") from exc

            if not isinstance(envelope, dict):
                raise McpClientError(f"Expected JSON object from `kimun repl`, got {type(envelope).__name__}")
            return envelope

    def close(self) -> None:
        """Close the persistent `kimun repl` subprocess cleanly (idempotent)."""
        with self._lock:
            if self._closed:
                return
            self._closed = True
            proc = self._proc
            self._proc = None
            if proc is None:
                return

            if proc.stdin is not None:
                try:
                    proc.stdin.close()
                except OSError:
                    pass

            if proc.poll() is None:
                try:
                    proc.wait(timeout=3.0)
                except subprocess.TimeoutExpired:
                    proc.terminate()
                    try:
                        proc.wait(timeout=2.0)
                    except subprocess.TimeoutExpired:
                        proc.kill()
                        proc.wait(timeout=2.0)

            for stream in (proc.stdout, proc.stderr):
                if stream is not None:
                    try:
                        stream.close()
                    except OSError:
                        pass

            if self._stderr_thread is not None:
                self._stderr_thread.join(timeout=1.0)

    def __enter__(self) -> KimunReplClient:
        return self

    def __exit__(self, _exc_type: Any, _exc: Any, _tb: Any) -> None:
        self.close()
