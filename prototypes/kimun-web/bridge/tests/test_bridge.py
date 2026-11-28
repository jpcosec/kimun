"""Tests for path confinement, persistent MCP client, and HTTP bridge endpoints."""

from __future__ import annotations

import concurrent.futures
import hashlib
import inspect
import json
import os
import re
import shutil
import subprocess
import tempfile
import threading
import unittest
from pathlib import Path
from urllib.error import HTTPError
from urllib.parse import quote
from urllib.request import Request, urlopen

try:
    from bridge.mcp_client import KimunMcpClient, McpClientError
    from bridge.path_guard import (
        PathConfinementError,
        classify_file_kind,
        resolve_safe_path,
    )
    from bridge.server import BridgeHandler, create_server, resolve_author
except ImportError:  # pragma: no cover
    import sys

    sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
    from bridge.mcp_client import KimunMcpClient, McpClientError
    from bridge.path_guard import (
        PathConfinementError,
        classify_file_kind,
        resolve_safe_path,
    )
    from bridge.server import BridgeHandler, create_server, resolve_author


def _git(cwd: Path, *args: str) -> str:
    res = subprocess.run(
        ["git", *args],
        cwd=str(cwd),
        capture_output=True,
        text=True,
        check=False,
    )
    if res.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)} failed: {res.stderr}")
    return res.stdout.strip()


class TestPathGuard(unittest.TestCase):
    def setUp(self) -> None:
        self.parent = Path(tempfile.mkdtemp(prefix="kimun-guard-"))
        self.root = self.parent / "repo"
        self.outside = self.parent / "outside"
        self.root.mkdir()
        self.outside.mkdir()

        (self.root / "docs").mkdir()
        (self.root / "kimun").mkdir()
        (self.root / ".git").mkdir()
        (self.root / ".kimun").mkdir()

        (self.root / "docs" / "spec.md").write_text("# Spec\n", encoding="utf-8")
        (self.root / "kimun" / "a.clj").write_text("(ns a)\n", encoding="utf-8")
        (self.root / ".git" / "HEAD").write_text("ref: refs/heads/main\n", encoding="utf-8")
        (self.root / ".kimun" / "store.edn").write_text("{}\n", encoding="utf-8")
        (self.outside / "secret.txt").write_text("top secret\n", encoding="utf-8")

        os.symlink(self.outside / "secret.txt", self.root / "escape.txt")
        os.symlink(self.outside / "missing.txt", self.root / "dangling_escape.txt")
        os.symlink(self.root / ".git", self.root / "git_shortcut")

    def tearDown(self) -> None:
        shutil.rmtree(self.parent, ignore_errors=True)

    def test_valid_markdown_and_clojure_paths(self) -> None:
        md = resolve_safe_path(self.root, "docs/spec.md", must_be_file=True)
        clj = resolve_safe_path(self.root, "kimun/a.clj", must_be_file=True)
        dot_md = resolve_safe_path(self.root, "./docs/spec.md", must_be_file=True)
        future = resolve_safe_path(self.root, "docs/future.md", must_be_file=False)

        self.assertEqual(md, Path(os.path.realpath(self.root / "docs" / "spec.md")))
        self.assertEqual(clj, Path(os.path.realpath(self.root / "kimun" / "a.clj")))
        self.assertEqual(dot_md, md)
        self.assertEqual(future, Path(os.path.realpath(self.root / "docs" / "future.md")))

    def test_rejects_traversal_absolute_internal_and_symlink_escapes(self) -> None:
        forbidden = [
            "",
            "   ",
            ".",
            "./",
            "../outside/secret.txt",
            "docs/../../outside/secret.txt",
            "/etc/passwd",
            "\\etc\\passwd",
            "docs\\spec.md",
            "C:\\Windows\\win.ini",
            ".git",
            ".git/HEAD",
            "sub/.git/config",
            ".kimun",
            ".kimun/store.edn",
            "escape.txt",
            "dangling_escape.txt",
            "git_shortcut/HEAD",
            "docs\x00.md",
        ]
        for bad in forbidden:
            with self.subTest(bad=bad):
                with self.assertRaises(PathConfinementError):
                    resolve_safe_path(self.root, bad)

    def test_rejects_directories_and_missing_when_must_be_file(self) -> None:
        with self.assertRaises(PathConfinementError):
            resolve_safe_path(self.root, "docs", must_be_file=True)
        with self.assertRaises(FileNotFoundError):
            resolve_safe_path(self.root, "docs/nope.md", must_be_file=True)

    def test_classify_file_kind(self) -> None:
        self.assertEqual(classify_file_kind("docs/spec.md"), "markdown")
        self.assertEqual(classify_file_kind("docs/note.MARKDOWN"), "markdown")
        self.assertEqual(classify_file_kind("kimun/a.clj"), "clojure")
        self.assertEqual(classify_file_kind("src/x.cljc"), "clojure")
        self.assertEqual(classify_file_kind("notes.txt"), "text")


class TestResolveAuthor(unittest.TestCase):
    def test_env_wins_over_git_user_name(self) -> None:
        root = Path(tempfile.mkdtemp(prefix="kimun-author-"))
        try:
            _git(root, "init", "-q")
            _git(root, "config", "user.name", "Repo Name")
            old = os.environ.pop("KIMUN_AUTHOR", None)
            try:
                self.assertEqual(resolve_author(root), "Repo Name")
                os.environ["KIMUN_AUTHOR"] = "  Env Name "
                self.assertEqual(resolve_author(root), "Env Name")
            finally:
                os.environ.pop("KIMUN_AUTHOR", None)
                if old is not None:
                    os.environ["KIMUN_AUTHOR"] = old
        finally:
            shutil.rmtree(root, ignore_errors=True)


class TestBridgeIntegration(unittest.TestCase):
    def setUp(self) -> None:
        self.parent = Path(tempfile.mkdtemp(prefix="kimun-bridge-test-"))
        self.repo = self.parent / "project"
        self.repo.mkdir()
        (self.repo / "docs").mkdir()
        (self.repo / "kimun").mkdir()
        (self.parent / "secret.txt").write_text("outside secret\n", encoding="utf-8")

        self.spec_v1 = (
            "# Spec\n"
            "\n"
            "First paragraph.\n"
            "\n"
            "Second paragraph.\n"
            "\n"
            "## Details\n"
            "\n"
            "Third paragraph.\n"
            "\n"
            "## Ephemeral\n"
            "\n"
            "Will disappear.\n"
        )
        self.a_clj = (
            "(ns proy.a)\n"
            "(relation anchors \"A is anchored in B.\")\n"
            "(relation isa \"A is a B.\")\n"
            "(anchors p1 (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1}))\n"
            "(anchors sec (at \"docs/spec.md\" [\"Spec\" \"Details\"]))\n"
            "(anchors sp (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 1} [0 5]))\n"
            "(anchors eph (at \"docs/spec.md\" [\"Spec\" \"Ephemeral\"]))\n"
            "(anchors nope (at \"docs/spec.md\" [\"Spec\"] {:type :paragraph :n 9}))\n"
            "(anchors self_code (at \"kimun/a.clj\"))\n"
            "(isa self_code SourceFile)\n"
            "(generated \"out/summary.md\"\n"
            "  (fn [ask]\n"
            "    (str \"# Summary\\n\\nTerms: \" (count ((:terms ask))) \"\\n\")))\n"
        )

        (self.repo / "docs" / "spec.md").write_text(self.spec_v1, encoding="utf-8")
        (self.repo / "kimun" / "a.clj").write_text(self.a_clj, encoding="utf-8")
        (self.repo / "notes.txt").write_text("plain text\n", encoding="utf-8")
        os.symlink(self.parent / "secret.txt", self.repo / "secret_link.txt")

        _git(self.repo, "init", "-q")
        _git(self.repo, "config", "user.email", "test@example.com")
        _git(self.repo, "config", "user.name", "Test")
        _git(self.repo, "add", "docs/spec.md", "kimun/a.clj", "notes.txt")
        _git(self.repo, "commit", "-qm", "base")
        self.base_sha = _git(self.repo, "rev-parse", "HEAD")

        self.server = create_server(self.repo, host="127.0.0.1", port=0, quiet=True)
        self.port = self.server.server_address[1]
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=3.0)
        shutil.rmtree(self.parent, ignore_errors=True)

    def _get(self, path: str, method: str = "GET") -> tuple[int, dict]:
        url = f"http://127.0.0.1:{self.port}{path}"
        req = Request(url, method=method)
        try:
            with urlopen(req, timeout=15.0) as resp:
                return resp.status, json.loads(resp.read().decode("utf-8"))
        except HTTPError as err:
            body = err.read().decode("utf-8")
            err.close()
            return err.code, json.loads(body)

    def test_persistent_mcp_and_read_only_endpoints(self) -> None:
        status_h1, health1 = self._get("/api/health")
        self.assertEqual(status_h1, 200)
        self.assertTrue(health1["ok"])
        self.assertEqual(health1["root"], os.path.realpath(self.repo))
        mcp_pid = health1["mcp_pid"]
        self.assertIsInstance(mcp_pid, int)
        self.assertGreater(mcp_pid, 0)

        # /api/files lists safe files with kinds and excludes symlink escape & .git
        status_files, files_payload = self._get("/api/files")
        self.assertEqual(status_files, 200)
        self.assertTrue(files_payload["ok"])
        by_path = {entry["path"]: entry["kind"] for entry in files_payload["files"]}
        self.assertEqual(
            by_path,
            {
                "docs/spec.md": "markdown",
                "kimun/a.clj": "clojure",
                "notes.txt": "text",
            },
        )
        self.assertNotIn("secret_link.txt", by_path)

        # /api/file reads .md and .clj cleanly with exact line count
        status_md, md_file = self._get(f"/api/file?path={quote('docs/spec.md')}")
        self.assertEqual(status_md, 200)
        self.assertEqual(md_file["kind"], "markdown")
        self.assertEqual(md_file["content"], self.spec_v1)
        self.assertEqual(md_file["line_count"], len(self.spec_v1.splitlines()))

        status_clj, clj_file = self._get(f"/api/file?path={quote('kimun/a.clj')}")
        self.assertEqual(status_clj, 200)
        self.assertEqual(clj_file["kind"], "clojure")
        self.assertEqual(clj_file["content"], self.a_clj)
        self.assertEqual(clj_file["line_count"], len(self.a_clj.splitlines()))

        # /api/anchors returns exact :lines matching lines of docs/spec.md, unresolved, and whole .clj
        status_anc, anc_payload = self._get("/api/anchors")
        self.assertEqual(status_anc, 200)
        self.assertTrue(anc_payload["ok"])
        anchors_by_term = {
            row["other"]["term"]: row
            for row in anc_payload["data"]["anchors"]
            if isinstance(row.get("other"), dict) and "term" in row["other"]
        }
        spec_lines = md_file["content"].splitlines()

        p1 = anchors_by_term["p1"]
        self.assertEqual(p1["kind"], "block")
        self.assertEqual(p1["status"], "resolved")
        self.assertEqual(p1["lines"], [2, 3])
        self.assertEqual(spec_lines[p1["lines"][0] : p1["lines"][1]], ["First paragraph."])

        sec = anchors_by_term["sec"]
        self.assertEqual(sec["kind"], "section")
        self.assertEqual(sec["status"], "resolved")
        self.assertEqual(sec["lines"], [6, 9])
        self.assertEqual(
            spec_lines[sec["lines"][0] : sec["lines"][1]],
            ["## Details", "", "Third paragraph."],
        )

        sp = anchors_by_term["sp"]
        self.assertEqual(sp["kind"], "span")
        self.assertEqual(sp["status"], "resolved")
        self.assertEqual(sp["lines"], [2, 3])

        nope = anchors_by_term["nope"]
        self.assertEqual(nope["status"], "unresolved")

        self_code = anchors_by_term["self_code"]
        self.assertEqual(self_code["kind"], "file")
        self.assertEqual(self_code["status"], "resolved")
        self.assertEqual(self_code["anchor"]["path"], "kimun/a.clj")

        # Filter /api/anchors by path=kimun/a.clj
        status_f, filtered = self._get(f"/api/anchors?path={quote('kimun/a.clj')}")
        self.assertEqual(status_f, 200)
        self.assertEqual(len(filtered["data"]["anchors"]), 1)
        self.assertEqual(filtered["data"]["anchors"][0]["anchor"]["path"], "kimun/a.clj")
        self.assertEqual(filtered["data"]["anchors"][0]["kind"], "file")
        self.assertEqual(filtered["data"]["anchors"][0]["status"], "resolved")

        # Mutate working tree and test /api/anchors?since=...
        edited_spec = (
            "# Spec\n"
            "\n"
            "First paragraph.\n"
            "\n"
            "Second paragraph.\n"
            "\n"
            "## Details\n"
            "\n"
            "Third paragraph edited.\n"
        )
        (self.repo / "docs" / "spec.md").write_text(edited_spec, encoding="utf-8")
        status_cmp, cmp_payload = self._get(f"/api/anchors?since={quote(self.base_sha)}")
        self.assertEqual(status_cmp, 200)
        cmp_by_term = {
            row["other"]["term"]: row
            for row in cmp_payload["data"]["anchors"]
        }
        self.assertEqual(cmp_by_term["p1"]["status"], "anchored")
        self.assertEqual(cmp_by_term["p1"]["lines"], [2, 3])
        self.assertEqual(cmp_by_term["sec"]["status"], "mutated")
        self.assertEqual(cmp_by_term["sec"]["lines"], [6, 9])
        self.assertEqual(cmp_by_term["eph"]["status"], "missing")
        self.assertEqual(cmp_by_term["nope"]["status"], "unknown")

        # /api/preview runs in-memory without writing out/summary.md
        status_prev, prev_payload = self._get(f"/api/preview?path={quote('out/summary.md')}")
        self.assertEqual(status_prev, 200)
        self.assertTrue(prev_payload["ok"])
        self.assertEqual(len(prev_payload["data"]["files"]), 1)
        self.assertEqual(prev_payload["data"]["files"][0]["path"], "out/summary.md")
        self.assertTrue(prev_payload["data"]["files"][0]["text"].startswith("# Summary\n"))
        self.assertFalse((self.repo / "out" / "summary.md").exists())

        # Concurrent requests share the same locked MCP client cleanly
        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
            futs = [
                pool.submit(self._get, "/api/files"),
                pool.submit(self._get, "/api/anchors"),
                pool.submit(self._get, f"/api/anchors?path={quote('docs/spec.md')}"),
                pool.submit(self._get, "/api/preview"),
            ]
            for fut in futs:
                st, body = fut.result(timeout=20.0)
                self.assertEqual(st, 200)
                self.assertTrue(body["ok"])

        # MCP subprocess stayed the exact same persistent process across all calls
        status_h2, health2 = self._get("/api/health")
        self.assertEqual(status_h2, 200)
        self.assertEqual(health2["mcp_pid"], mcp_pid)

    def test_error_status_mapping_and_security(self) -> None:
        # 403 on path traversal, .git, .kimun, symlink escape, and directory
        for bad_path in ("../secret.txt", ".git/HEAD", ".kimun/seen.edn", "secret_link.txt", "docs"):
            with self.subTest(bad_path=bad_path):
                code, payload = self._get(f"/api/file?path={quote(bad_path)}")
                self.assertEqual(code, 403)
                self.assertFalse(payload["ok"])
                self.assertEqual(payload["error"]["type"], "path/forbidden")

        for endpoint in ("/api/anchors?path=../secret.txt", "/api/preview?path=.git/HEAD"):
            code, payload = self._get(endpoint)
            self.assertEqual(code, 403)
            self.assertFalse(payload["ok"])

        # 404 on missing file and unknown route
        code_404, p_404 = self._get(f"/api/file?path={quote('docs/missing.md')}")
        self.assertEqual(code_404, 404)
        self.assertFalse(p_404["ok"])

        code_route, _ = self._get("/api/does-not-exist")
        self.assertEqual(code_route, 404)

        # 400 on missing/empty required query param
        code_400, p_400 = self._get("/api/file")
        self.assertEqual(code_400, 400)
        self.assertFalse(p_400["ok"])

        # 405 on write HTTP methods
        code_405, p_405 = self._get("/api/file?path=notes.txt", method="POST")
        self.assertEqual(code_405, 405)
        self.assertFalse(p_405["ok"])

        # 502 on MCP/CLI failure
        code_502_since, p_502_since = self._get("/api/anchors?since=nonexistent_sha")
        self.assertEqual(code_502_since, 502)
        self.assertFalse(p_502_since["ok"])
        self.assertEqual(p_502_since["error"]["type"], "git/unknown-commit")

        code_502_prev, p_502_prev = self._get("/api/preview?path=docs/undeclared.md")
        self.assertEqual(code_502_prev, 502)
        self.assertFalse(p_502_prev["ok"])
        self.assertEqual(p_502_prev["error"]["type"], "declare/unknown-generated")

    def test_loopback_cors_policy(self) -> None:
        url_health = f"http://127.0.0.1:{self.port}/api/health"
        req_ok = Request(url_health, method="GET", headers={"Origin": "http://127.0.0.1:5173"})
        with urlopen(req_ok, timeout=10.0) as resp:
            self.assertEqual(resp.status, 200)
            self.assertEqual(resp.headers.get("Access-Control-Allow-Origin"), "http://127.0.0.1:5173")
            self.assertEqual(resp.headers.get("Vary"), "Origin")

        url_files = f"http://127.0.0.1:{self.port}/api/files"
        req_opt_ok = Request(url_files, method="OPTIONS", headers={"Origin": "http://127.0.0.1:5173"})
        with urlopen(req_opt_ok, timeout=10.0) as resp:
            self.assertEqual(resp.status, 204)
            self.assertEqual(resp.headers.get("Access-Control-Allow-Origin"), "http://127.0.0.1:5173")
            self.assertEqual(resp.headers.get("Access-Control-Allow-Methods"), "GET, OPTIONS")

        req_evil_get = Request(url_health, method="GET", headers={"Origin": "https://evil.example"})
        with urlopen(req_evil_get, timeout=10.0) as resp:
            self.assertEqual(resp.status, 200)
            self.assertIsNone(resp.headers.get("Access-Control-Allow-Origin"))

        req_evil_opt = Request(url_files, method="OPTIONS", headers={"Origin": "https://evil.example"})
        with self.assertRaises(HTTPError) as ctx:
            urlopen(req_evil_opt, timeout=10.0)
        self.assertEqual(ctx.exception.code, 403)
        ctx.exception.close()

    def test_mcp_client_protocol_error_and_context_manager(self) -> None:
        with KimunMcpClient(self.repo) as client:
            self.assertIsNotNone(client.pid)
            with self.assertRaises(McpClientError) as ctx:
                client.call_tool("kimun_unknown_tool", {})
            self.assertEqual(ctx.exception.code, -32602)
        self.assertIsNone(client.pid)


class TestBridgeWritableAndSexpr(unittest.TestCase):
    def setUp(self) -> None:
        self.parent = Path(tempfile.mkdtemp(prefix="kimun-bridge-write-"))
        self.repo = self.parent / "project"
        self.repo.mkdir()
        (self.repo / "docs").mkdir()
        (self.repo / "src").mkdir()
        (self.repo / "kimun").mkdir()

        (self.repo / "docs" / "guide.md").write_text(
            "# Guide\n\nIntro paragraph.\n\n## Details\n\nBody text.\n",
            encoding="utf-8",
        )
        (self.repo / "src" / "app.clj").write_text(
            "(ns sample.app\n  \"App ns.\")\n\n(defn hello\n  \"Says hi.\"\n  [x]\n  x)\n",
            encoding="utf-8",
        )
        (self.repo / "kimun" / "rules.clj").write_text(
            "(ns sample.rules)\n"
            "(def-type DocNote {:kind :document :sections [\"Details\"]})\n"
            "(def-type PureFn {:kind :defn :has-docstring? true})\n"
            "(type-of (at \"docs/guide.md\") DocNote)\n"
            "(type-of (at \"src/app.clj\" {:defn \"hello\"}) PureFn)\n",
            encoding="utf-8",
        )

        _git(self.repo, "init", "-q")
        _git(self.repo, "config", "user.email", "test@example.com")
        _git(self.repo, "config", "user.name", "Test")
        _git(self.repo, "add", "docs/guide.md", "src/app.clj", "kimun/rules.clj")
        _git(self.repo, "commit", "-qm", "base")

        self.server = create_server(self.repo, host="127.0.0.1", port=0, writable=True, quiet=True)
        self.port = self.server.server_address[1]
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=3.0)
        shutil.rmtree(self.parent, ignore_errors=True)

    def _req(self, path: str, body: dict | None = None) -> tuple[int, dict]:
        url = f"http://127.0.0.1:{self.port}{path}"
        if body is None:
            req = Request(url, method="GET")
        else:
            raw = json.dumps(body).encode("utf-8")
            req = Request(url, data=raw, method="POST", headers={"Content-Type": "application/json"})
        try:
            with urlopen(req, timeout=20.0) as resp:
                return resp.status, json.loads(resp.read().decode("utf-8"))
        except HTTPError as err:
            raw = err.read().decode("utf-8")
            err.close()
            return err.code, json.loads(raw)

    def test_stateful_sexpr_repl_graph_types_and_authoring(self) -> None:
        st_cat, cat = self._req("/api/catalog")
        self.assertEqual(st_cat, 200)
        self.assertTrue(cat["ok"])
        self.assertTrue(any(e["name"] == "decompose-doc" for e in cat["data"]["value"]["sdk"]))

        # Persistent stateful S-expr + comments across multiple requests
        st1, ev1 = self._req("/api/eval", {"code": "(def step 40) ; bind var\n(+ step 2)", "write": True})
        self.assertEqual(st1, 200)
        self.assertEqual(ev1["data"]["value"], 42)
        st2, ev2 = self._req("/api/eval", {"code": "(+ step 10)", "write": True})
        self.assertEqual(st2, 200)
        self.assertEqual(ev2["data"]["value"], 50)

        # Unbalanced S-expr returns 422 without killing stateful REPL session
        st_bad, bad = self._req("/api/eval", {"code": "(defn broken [", "write": True})
        self.assertEqual(st_bad, 422)
        self.assertEqual(bad["error"]["type"], "session/syntax")
        st3, ev3 = self._req("/api/eval", {"code": "step", "write": True})
        self.assertEqual(st3, 200)
        self.assertEqual(ev3["data"]["value"], 40)

        # Read-only eval forbids writes
        st_ro, ro = self._req("/api/eval", {"code": "(write-file! \"docs/guide.md\" \"x\")", "write": False})
        self.assertEqual(st_ro, 403)
        self.assertEqual(ro["error"]["type"], "eval/read-only")

        # Graph & universal types endpoints
        st_g, graph = self._req("/api/graph")
        self.assertEqual(st_g, 200)
        self.assertGreater(len(graph["data"]["value"]["nodes"]), 0)
        self.assertGreater(len(graph["data"]["value"]["edges"]), 0)

        st_t, types = self._req("/api/types")
        self.assertEqual(st_t, 200)
        self.assertTrue(types["data"]["value"]["validation"]["ok?"])

        # Authoring decompose, save, and declare-add
        st_doc, doc = self._req(f"/api/author/document?path={quote('src/app.clj')}")
        self.assertEqual(st_doc, 200)
        val = doc["data"]["value"]
        self.assertEqual(val["kind"], "clojure")
        self.assertEqual([b["kind"] for b in val["blocks"]], ["ns", "defn"])

        st_save, saved = self._req(
            "/api/author/save",
            {
                "path": "docs/guide.md",
                "blocks": [
                    {"id": "b-0", "content": "# Guide"},
                    {"id": "b-1", "content": "Updated intro."},
                    {"id": "b-2", "content": "## Details"},
                    {"id": "b-3", "content": "Updated body."},
                ],
            },
        )
        self.assertEqual(st_save, 200)
        self.assertIn("Updated body.", (self.repo / "docs" / "guide.md").read_text(encoding="utf-8"))

        st_dec, dec = self._req(
            "/api/author/declare",
            {
                "to": "kimun/rules.clj",
                "form": "(type-of (at \"src/app.clj\" {:ns \"sample.app\"}) PureFn)",
            },
        )
        self.assertEqual(st_dec, 200)
        self.assertTrue(dec["data"]["value"]["added"])
        rules_text = (self.repo / "kimun" / "rules.clj").read_text(encoding="utf-8")
        self.assertIn("{:ns \"sample.app\"}", rules_text)
        # Principle 6: what the bridge writes says who wrote it (git user.name of the root here).
        self.assertRegex(
            rules_text,
            r'\n\^\{:by "Test" :at "\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ"\} \(type-of \(at "src/app\.clj"',
        )
        self.assertEqual(
            {(p["how"], p["by"]) for p in dec["data"]["value"]["propositions"]},
            {("declared", "Test")},
        )

        # Check path escape rejection
        st_esc, _ = self._req("/api/author/save", {"path": "../evil.md", "content": "x"})
        self.assertEqual(st_esc, 403)

    def test_resolve_endpoint_answers_refs_and_404_for_unknown(self) -> None:
        ref = 'at:src/app.clj#[{:defn "hello"}]'
        st, res = self._req(f"/api/resolve?ref={quote(ref)}")
        self.assertEqual(st, 200)
        self.assertTrue(res["ok"])
        val = res["data"]["value"]
        self.assertEqual(val["ref"], ref)
        self.assertEqual(val["kind"], "anchor")
        self.assertEqual(val["origin"], "source")
        self.assertEqual(val["status"], "resolved")
        self.assertEqual(val["types"], ["PureFn"])
        self.assertEqual(val["views"], ["graph", "document", "ide"])

        st_t, term = self._req(f"/api/resolve?ref={quote('term:DocNote')}")
        self.assertEqual(st_t, 200)
        self.assertEqual(term["data"]["value"]["ref"], "DocNote")
        self.assertEqual(term["data"]["value"]["origin"], "own")

        st_u, unknown = self._req(f"/api/resolve?ref={quote('NoSuchTerm')}")
        self.assertEqual(st_u, 404)
        self.assertFalse(unknown["ok"])
        self.assertEqual(unknown["error"]["type"], "ref/unknown")

        st_m, missing = self._req("/api/resolve")
        self.assertEqual(st_m, 400)
        self.assertEqual(missing["error"]["type"], "http/bad-request")

    def test_view_endpoints_answer_specs_declared_views_and_typed_errors(self) -> None:
        (self.repo / "kimun" / "views.clj").write_text(
            "(ns sample.views)\n"
            "(def-view typed-docs \"What is a DocNote.\" {:focus \"DocNote\" :direction :in})\n",
            encoding="utf-8",
        )
        st, res = self._req("/api/view", {"spec": {"focus": "DocNote", "depth": 1, "direction": "in"}})
        self.assertEqual(st, 200, res)
        val = res["data"]["value"]
        self.assertEqual([n["id"] for n in val["nodes"]], ["DocNote", "at:docs/guide.md"])
        self.assertEqual(val["nodes"][1]["parent"], "DocNote")
        self.assertEqual([(e["source"], e["target"], e["relation"]) for e in val["edges"]],
                         [("at:docs/guide.md", "DocNote", "isa")])
        self.assertFalse(val["truncated"])
        self.assertEqual(val["hidden-edges"], 0)
        # Principle 7: the zone says how firm it stands (DocNote stands on docs/guide.md).
        self.assertEqual(val["looked"], {"mode": "focus", "depth": 1, "direction": "in", "limit": 200,
                                         "truncated": False, "hidden-edges": 0,
                                         "certainty": {"firm": 1, "moved": 0, "loose": 0, "none": 1}})
        self.assertEqual(val["nodes"][0]["certainty"], "firm")

        # An empty doc: focus says why (principle 8): no marking, or no file.
        (self.repo / "docs" / "plain.md").write_text("# Plain\n", encoding="utf-8")
        reasons = {}
        for path in ("docs/plain.md", "docs/nope.md"):
            st_d, doc = self._req("/api/view", {"spec": {"focus": f"doc:{path}"}})
            self.assertEqual(st_d, 200, doc)
            self.assertEqual(doc["data"]["value"]["nodes"], [])
            reasons[path] = doc["data"]["value"]["looked"].get("empty-reason")
        self.assertEqual(reasons, {"docs/plain.md": "sin-marcado", "docs/nope.md": "archivo-inexistente"})

        # `edges` travels to kimun: "all" or "tree" pass, anything else is view/invalid.
        st_all, all_edges = self._req("/api/view", {"spec": {"focus": "DocNote", "direction": "in", "edges": "all"}})
        self.assertEqual(st_all, 200, all_edges)
        self.assertEqual(all_edges["data"]["value"]["spec"]["edges"], "all")
        st_ie, bad_edges = self._req("/api/view", {"spec": {"focus": "DocNote", "edges": "some"}})
        self.assertEqual(st_ie, 400)
        self.assertEqual(bad_edges["error"]["type"], "view/invalid")

        st_v, named = self._req("/api/view", {"view": "typed-docs"})
        self.assertEqual(st_v, 200, named)
        self.assertEqual(named["data"]["value"]["view"], "typed-docs")
        self.assertEqual(len(named["data"]["value"]["nodes"]), 2)

        st_q, q = self._req("/api/view", {"spec": {"query": "[:find ?n :where [?e :term/name ?n]]"}})
        self.assertEqual(st_q, 200, q)
        self.assertEqual([n["id"] for n in q["data"]["value"]["nodes"]], ["DocNote", "PureFn"])

        st_l, listed = self._req("/api/views")
        self.assertEqual(st_l, 200)
        self.assertEqual([v["name"] for v in listed["data"]["value"]], ["typed-docs"])

        st_bad, bad = self._req("/api/view", {"spec": {"focus": "DocNote", "hierarchy": "Doc"}})
        self.assertEqual(st_bad, 400)
        self.assertEqual(bad["error"]["type"], "view/invalid")

        st_u, unknown = self._req("/api/view", {"view": "nope"})
        self.assertEqual(st_u, 404)
        self.assertEqual(unknown["error"]["type"], "view/unknown")

        st_k, inj = self._req("/api/view", {"spec": {"focus} (write-file! \"x\" \"y\") {": 1}})
        self.assertEqual(st_k, 400)
        self.assertEqual(inj["error"]["type"], "http/bad-request")
        self.assertFalse((self.repo / "x").exists())

    def test_notations_and_view_drawn_with_a_notation(self) -> None:
        st, listed = self._req("/api/notations")
        self.assertEqual(st, 200, listed)
        ids = [n["id"] for n in listed["data"]["value"]]
        self.assertEqual(len(ids), 10)
        self.assertIn("statechart", ids)
        self.assertIn("mindmap", ids)
        self.assertIn("hierarchy", ids)

        st_r, drawn = self._req("/api/view", {"spec": {"focus": "DocNote", "direction": "in"}, "notation": "mindmap"})
        self.assertEqual(st_r, 200, drawn)
        val = drawn["data"]["value"]
        self.assertEqual(val["notation"], "mindmap")
        self.assertEqual(val["layout"], {"kind": "tree", "direction": "LR", "root": "DocNote"})
        self.assertEqual([(n["id"], n["glyph"]) for n in val["nodes"]],
                         [("DocNote", "mindmap.root"), ("at:docs/guide.md", "mindmap.topic")])
        self.assertEqual([(l["source"], l["target"], l["draw"], l["target_end"]) for l in val["links"]],
                         [("at:docs/guide.md", "DocNote", "line", "none")])

        st_u, unknown = self._req("/api/view", {"spec": {"focus": "DocNote"}, "notation": "nope"})
        self.assertEqual(st_u, 404)
        self.assertEqual(unknown["error"]["type"], "notation/unknown")

        st_b, both = self._req("/api/view", {"spec": {"focus": "DocNote"}, "view": "x", "notation": "mindmap"})
        self.assertEqual(st_b, 400)
        self.assertEqual(both["error"]["type"], "view/invalid")

        st_n, neither = self._req("/api/view", {"notation": "mindmap"})
        self.assertEqual(st_n, 400)
        self.assertEqual(neither["error"]["type"], "http/bad-request")

    def _raw(self, path: str, body: dict | None = None) -> tuple[int, str, str]:
        url = f"http://127.0.0.1:{self.port}{path}"
        if body is None:
            req = Request(url, method="GET")
        else:
            req = Request(url, data=json.dumps(body).encode("utf-8"), method="POST",
                          headers={"Content-Type": "application/json"})
        try:
            with urlopen(req, timeout=20.0) as resp:
                self._last_headers = resp.headers
                return resp.status, resp.headers.get("Content-Type", ""), resp.read().decode("utf-8")
        except HTTPError as err:
            raw = err.read().decode("utf-8")
            ctype = err.headers.get("Content-Type", "")
            err.close()
            return err.code, ctype, raw

    def test_view_export_answers_the_spec_yaml(self) -> None:
        import yaml

        (self.repo / "kimun" / "states.clj").write_text(
            "(ns sample.states)\n"
            "(relation transitions_to \"A state goes to another.\")\n"
            "(transitions_to Door.Open Door.Closed)\n"
            "(def-view door \"The door.\" {:hierarchy \"Door\"})\n",
            encoding="utf-8",
        )
        st, ctype, text = self._raw("/api/view/export?view=door&notation=statechart")
        self.assertEqual(st, 200, text)
        self.assertEqual(self._last_headers.get("X-Kimun-Lost"), "0,0", "a statechart of states comes back whole")
        self.assertTrue(ctype.startswith("text/yaml"), ctype)
        spec = yaml.safe_load(text)
        self.assertEqual((spec["id"], spec["title"], spec["type"], spec["version"]),
                         ("door", "The door.", "state", "1"))
        self.assertEqual(spec["data"]["transitions"], [{"from": "Door_Open", "to": "Door_Closed", "on": "transitions_to"}])

        st_p, ctype_p, posted = self._raw("/api/view/export", {"spec": {"focus": "Door.Open"}, "notation": "component"})
        self.assertEqual(st_p, 200, posted)
        self.assertTrue(ctype_p.startswith("text/yaml"), ctype_p)
        self.assertEqual(yaml.safe_load(posted)["id"], "kimun-view")

        st_u, ctype_u, unsupported = self._raw("/api/view/export?view=door&notation=mindmap")
        self.assertEqual(st_u, 422, unsupported)
        self.assertTrue(ctype_u.startswith("application/json"), ctype_u)
        self.assertEqual(json.loads(unsupported)["error"]["type"], "export/unsupported")

        st_v, _, unknown = self._raw("/api/view/export?view=nope&notation=statechart")
        self.assertEqual(st_v, 404, unknown)
        self.assertEqual(json.loads(unknown)["error"]["type"], "view/unknown")

        st_n, _, missing = self._raw("/api/view/export?view=door")
        self.assertEqual(st_n, 400, missing)
        self.assertEqual(json.loads(missing)["error"]["type"], "http/bad-request")

    def test_view_check_answers_what_the_way_back_lost(self) -> None:
        (self.repo / "kimun" / "shapes.clj").write_text(
            "(ns sample.shapes)\n"
            "(relation inheritance \"A is a B.\")\n"
            "(relation documents \"A documents B.\")\n"
            "(inheritance Shape.Circle Shape.Base)\n"
            "(documents Shape Shape.Circle)\n",
            encoding="utf-8",
        )
        st, res = self._req("/api/view/check", {"spec": {"hierarchy": "Shape"}, "notation": "uml-class"})
        self.assertEqual(st, 200, res)
        proj = res["data"]["value"]["projection"]
        self.assertEqual((proj["rules"], proj["conserves"], proj["check"]),
                         ("specIR class desde la notación uml-class", "part", "roundtrip"))
        self.assertEqual(proj["lost"], {"nodes": [], "edges": [["Shape", "contains", "Shape.Base"],
                                                                ["Shape", "contains", "Shape.Circle"]]})
        self.assertIn('"type": "class"', res["data"]["value"]["yaml"])
        st_x, _, _ = self._raw("/api/view/export", {"spec": {"hierarchy": "Shape"}, "notation": "uml-class"})
        self.assertEqual(st_x, 200)
        self.assertEqual(self._last_headers.get("X-Kimun-Lost"), "0,2")
        st_u, unsupported = self._req("/api/view/check", {"spec": {"hierarchy": "Shape"}, "notation": "mindmap"})
        self.assertEqual(st_u, 422, unsupported)
        self.assertEqual(unsupported["error"]["type"], "export/unsupported")

    def test_author_writes_with_stale_expected_hash_answer_409(self) -> None:
        guide = self.repo / "docs" / "guide.md"
        st_doc, doc = self._req(f"/api/author/document?path={quote('docs/guide.md')}")
        self.assertEqual(st_doc, 200)
        read_hash = doc["data"]["value"]["content-hash"]
        self.assertEqual(read_hash, hashlib.sha256(guide.read_bytes()).hexdigest())

        external = "# Guide\n\nChanged by another session.\n"
        guide.write_text(external, encoding="utf-8")
        st_conf, conf = self._req(
            "/api/author/save",
            {"path": "docs/guide.md", "blocks": [{"content": "# Guide"}, {"content": "My draft."}],
             "expected_hash": read_hash},
        )
        self.assertEqual(st_conf, 409)
        self.assertFalse(conf["ok"])
        self.assertEqual(conf["error"]["type"], "authoring/conflict")
        self.assertEqual(conf["error"]["data"]["expected"], read_hash)
        self.assertEqual(conf["error"]["data"]["actual"], hashlib.sha256(guide.read_bytes()).hexdigest())
        self.assertEqual(guide.read_text(encoding="utf-8"), external)

        fresh = hashlib.sha256(guide.read_bytes()).hexdigest()
        st_ok, ok = self._req(
            "/api/author/save",
            {"path": "docs/guide.md", "content": "# Guide\n\nFirst.\n", "expected_hash": fresh},
        )
        self.assertEqual(st_ok, 200)
        self.assertTrue(ok["data"]["value"]["written"])
        st_ok2, _ = self._req(
            "/api/author/save",
            {"path": "docs/guide.md", "content": "# Guide\n\nSecond.\n",
             "expected_hash": ok["data"]["value"]["document"]["content-hash"]},
        )
        self.assertEqual(st_ok2, 200)
        self.assertEqual(guide.read_text(encoding="utf-8"), "# Guide\n\nSecond.\n")

        # declare-add! only appends: with a stale hash it appends to the file as
        # it is now and says so (task-editar-conserva-lo-ajeno).
        rules = self.repo / "kimun" / "rules.clj"
        before = rules.read_text(encoding="utf-8")
        st_dec, dec = self._req(
            "/api/author/declare",
            {"to": "kimun/rules.clj", "form": "(type-of (at \"src/app.clj\" {:ns \"sample.app\"}) PureFn)",
             "expected_hash": read_hash},
        )
        self.assertEqual(st_dec, 200, dec)
        self.assertTrue(dec["data"]["value"]["merged"])
        self.assertTrue(rules.read_text(encoding="utf-8").startswith(before))

    def test_stale_save_with_base_merges_or_answers_the_clash(self) -> None:
        """docs/v2/principios.md, Editar: `base` (the text that was read) makes a
        stale save keep changes made elsewhere, and a clash comes back as 409
        with `conflicts`."""
        guide = self.repo / "docs" / "guide.md"
        guide.write_text("# Guide\n\nFirst.\n\nSecond.\n", encoding="utf-8")
        _, doc = self._req(f"/api/author/document?path={quote('docs/guide.md')}")
        base, read_hash = doc["data"]["value"]["content"], doc["data"]["value"]["content-hash"]
        guide.write_text("# Guide\n\nFirst.\n\nSecond, from outside.\n", encoding="utf-8")
        st, res = self._req(
            "/api/author/save",
            {"path": "docs/guide.md", "content": "# Guide\n\nFirst, mine.\n\nSecond.\n",
             "expected_hash": read_hash, "base": base},
        )
        self.assertEqual(st, 200, res)
        self.assertTrue(res["data"]["value"]["merged"])
        merged = "# Guide\n\nFirst, mine.\n\nSecond, from outside.\n"
        self.assertEqual(guide.read_text(encoding="utf-8"), merged)

        guide.write_text("# Guide\n\nFirst, outside.\n\nSecond, from outside.\n", encoding="utf-8")
        st_c, conf = self._req(
            "/api/author/save",
            {"path": "docs/guide.md", "content": merged.replace("First, mine.", "First, mine again."),
             "expected_hash": res["data"]["value"]["document"]["content-hash"], "base": merged},
        )
        self.assertEqual(st_c, 409, conf)
        self.assertEqual(conf["error"]["data"]["conflicts"],
                         [{"base-from": 2, "base-to": 3, "ours": ["First, mine again."], "theirs": ["First, outside."]}])
        self.assertEqual(guide.read_text(encoding="utf-8"), "# Guide\n\nFirst, outside.\n\nSecond, from outside.\n")

    def test_a_save_that_breaks_the_declarations_is_refused(self) -> None:
        rules = self.repo / "kimun" / "rules.clj"
        before = rules.read_text(encoding="utf-8")
        st, res = self._req("/api/author/save", {"path": "kimun/rules.clj", "content": "(ns sample.rules)\n(nope a b)\n"})
        self.assertNotEqual(st, 200, res)
        self.assertEqual(res["error"]["type"], "declare/unresolved")
        self.assertEqual(rules.read_text(encoding="utf-8"), before)

    def test_certainty_consequences_and_reanchor(self) -> None:
        """Principle 7 over HTTP: certainty and consequences calculated now,
        and re-anchoring with a reason, signed by the bridge author."""
        (self.repo / "kimun" / "sosten.clj").write_text(
            "(ns sample.sosten)\n"
            "(relation apoya \"A apoya B.\")\n"
            "(relation sigue \"A sigue a B.\")\n"
            "(apoya (at \"docs/guide.md\" [\"Guide\" \"Details\"] {:type :paragraph :n 1}) Decision)\n"
            "(sigue Tarea Decision)\n",
            encoding="utf-8",
        )
        st, res = self._req("/api/certainty")
        self.assertEqual(st, 200, res)
        self.assertEqual(res["data"]["value"], {"Decision": "firm", "DocNote": "firm", "PureFn": "firm"})

        (self.repo / "docs" / "guide.md").write_text("# Guide\n\nIntro paragraph.\n\n## Details\n", encoding="utf-8")
        st_one, one = self._req(f"/api/certainty?ref={quote('Decision')}")
        self.assertEqual(st_one, 200, one)
        anchor = 'at:docs/guide.md#[["Guide" "Details"] {:type :paragraph, :n 1}]'
        self.assertEqual(one["data"]["value"], {"ref": "Decision", "state": "loose",
                                                "supports": [{"ref": anchor, "status": "missing"}]})
        st_none, none = self._req(f"/api/certainty?ref={quote('Tarea')}")
        self.assertEqual(st_none, 404, none)
        self.assertEqual(none["error"]["type"], "support/no-supports")

        st_c, cons = self._req("/api/consequences")
        self.assertEqual(st_c, 200, cons)
        # The file differs from HEAD (the stored fingerprint), so DocNote, typed on the whole
        # file, is loose too; it reaches nothing.
        self.assertEqual(cons["data"]["value"], [{"from": "Decision", "state": "loose", "reaches": ["Tarea"]},
                                                 {"from": "DocNote", "state": "loose", "reaches": []}])

        new_at = 'at:docs/guide.md#[["Guide"] {:type :paragraph :n 1}]'
        st_nr, nr = self._req("/api/reanchor", {"node": "Decision", "at": new_at, "reason": ""})
        self.assertEqual(st_nr, 400, nr)
        self.assertEqual(nr["error"]["type"], "support/no-reason")
        st_na, na = self._req("/api/reanchor", {"node": "Tarea", "at": new_at, "reason": "porque sí"})
        self.assertEqual(st_na, 404, na)
        self.assertEqual(na["error"]["type"], "support/no-anchor")

        st_r, r = self._req("/api/reanchor", {"node": "Decision", "at": new_at, "reason": "el párrafo pasó a la intro"})
        self.assertEqual(st_r, 200, r)
        self.assertTrue(r["data"]["value"]["added"])
        text = (self.repo / "kimun" / "sosten.clj").read_text(encoding="utf-8")
        self.assertRegex(text, r'\^\{:by "Test" :at "[^"]+" :reason "el párrafo pasó a la intro" :replaces "[0-9a-f]+"\} '
                               r'\(apoya \(at "docs/guide\.md" \["Guide"\] \{:type :paragraph, :n 1\}\) Decision\)\n$')
        st_f, firm = self._req(f"/api/certainty?ref={quote('Decision')}")
        self.assertEqual(firm["data"]["value"]["state"], "firm", firm)

    def test_every_route_sends_one_sdk_operation(self) -> None:
        """docs/v2/principios.md, Editar: each entry only exposes an operation.
        A spy records what every route sends to the REPL and to MCP: one
        `(op args...)` call with `op` in the catalog kimun answers (no nested
        call), or one MCP tool the server lists."""
        repl = self.server.get_repl_client()
        catalog = repl.eval("(sdk-catalog)")["data"]["value"]
        ops = {e["name"] for e in catalog["sdk"]}
        ops |= {e["form"].lstrip("(").split()[0].rstrip(")") for e in catalog["repl"]}
        tools = {t["name"] for t in self.server.mcp_client._request("tools/list", {})["tools"]}
        self.assertIn("read-file", ops)
        self.assertIn("kimun_declare_members", tools)

        calls: list[tuple] = []
        real_eval, real_tool = repl.eval, self.server.mcp_client.call_tool

        def spy_eval(code: str) -> dict:
            calls.append(("repl", code))
            return real_eval(code)

        def spy_tool(name: str, arguments: dict | None = None) -> dict:
            calls.append(("mcp", name, arguments or {}))
            return real_tool(name, arguments)

        repl.eval = spy_eval  # type: ignore[method-assign]
        self.server.mcp_client.call_tool = spy_tool  # type: ignore[method-assign]

        def one_call(code: str) -> bool:
            bare = re.sub(r'"(?:\\.|[^"\\])*"', '""', code).strip()
            m = re.fullmatch(r"\(([^\s()\[\]{}]+)([^()]*)\)", bare)
            return bool(m) and m.group(1) in ops

        requests = [
            ("GET", "/api/catalog", None),
            ("GET", "/api/files", None),
            ("GET", f"/api/file?path={quote('docs/guide.md')}", None),
            ("GET", "/api/anchors", None),
            ("GET", f"/api/preview?path={quote('out/x.md')}", None),
            ("GET", "/api/graph?limit=5", None),
            ("GET", f"/api/resolve?ref={quote('at:src/app.clj')}", None),
            ("GET", "/api/views", None),
            ("GET", "/api/notations", None),
            ("GET", "/api/view/export?view=nope&notation=statechart", None),
            ("GET", "/api/types", None),
            ("GET", "/api/plugins", None),
            ("GET", f"/api/author/document?path={quote('docs/guide.md')}", None),
            ("POST", "/api/eval", {"code": "(views)", "write": False}),
            ("POST", "/api/eval", {"code": "(views)", "write": True}),
            ("POST", "/api/view", {"spec": {"query": "[:find ?x :where [?x :a \"(do)\"]]"}}),
            ("POST", "/api/view/export", {"view": "nope", "notation": "statechart"}),
            ("POST", "/api/view/check", {"view": "nope", "notation": "statechart"}),
            ("POST", "/api/author/save", {"path": "docs/guide.md", "blocks": [{"content": "# Guide"}]}),
            ("POST", "/api/author/save", {"path": "docs/guide.md", "content": "# Guide\n\nBody.\n"}),
            ("POST", "/api/author/declare", {"to": "kimun/rules.clj", "form": "(type-of (at \"src/app.clj\") PureFn)"}),
            ("GET", "/api/certainty", None),
            ("GET", f"/api/consequences?ref={quote('DocNote')}", None),
            ("POST", "/api/reanchor", {"node": "DocNote", "at": "at:docs/guide.md", "reason": "x"}),
        ]
        routed = {(m, r.split("?")[0]) for m, r, _ in requests}
        declared = {("GET", r) for r in re.findall(r'"(/api/[a-z/]+)"', inspect.getsource(BridgeHandler.do_GET))}
        declared |= {("POST", r) for r in re.findall(r'"(/api/[a-z/]+)"', inspect.getsource(BridgeHandler.do_POST))}
        self.assertEqual(declared - {("GET", "/api/health")}, routed, "every route but health is exercised")

        for method, path, body in requests:
            with self.subTest(method=method, path=path):
                calls.clear()
                self._req(path, body if method == "POST" else None)
                self.assertEqual(len(calls), 1, calls)
                call = calls[0]
                if call[0] == "repl":
                    self.assertTrue(one_call(call[1]), call[1])
                else:
                    self.assertIn(call[1], tools)
                    if call[1] == "kimun_eval":
                        self.assertTrue(one_call(call[2]["code"]), call[2])

        calls.clear()
        self._req("/api/health")
        self.assertEqual(calls, [], "health answers the bridge's own state, no operation")


if __name__ == "__main__":
    unittest.main()
