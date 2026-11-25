"""Project-confined path validation for the read-only kimun-web bridge."""

from __future__ import annotations

import os
from pathlib import Path

_FORBIDDEN_SEGMENTS = frozenset({".git", ".kimun"})
_MARKDOWN_SUFFIXES = frozenset({".md", ".markdown"})
_CLOJURE_SUFFIXES = frozenset({".clj", ".cljc", ".cljs", ".edn"})


class PathConfinementError(ValueError):
    """Raised when a requested path violates project-root confinement rules."""


def normalize_rel_path(rel_path: str) -> str:
    """Validate and normalize a relative path inside the project root.

    Rejects empty/blank paths, NUL bytes, leading `/` or `\\`, any backslash,
    Windows drive prefixes, `..` or `.` segments, and `.git` / `.kimun`
    entries. Strips redundant leading `./` prefixes.
    """
    if not isinstance(rel_path, str) or not rel_path or rel_path.strip() == "":
        raise PathConfinementError("Path must be a non-empty relative string")
    if "\x00" in rel_path:
        raise PathConfinementError("Path must not contain NUL bytes")
    if rel_path.startswith("/") or rel_path.startswith("\\") or "\\" in rel_path:
        raise PathConfinementError(f"Absolute or backslash path is forbidden: {rel_path!r}")
    if os.path.isabs(rel_path) or (len(rel_path) >= 2 and rel_path[1] == ":" and rel_path[0].isalpha()):
        raise PathConfinementError(f"Absolute path is forbidden: {rel_path!r}")

    cleaned = rel_path
    while cleaned.startswith("./"):
        cleaned = cleaned[2:]
    if not cleaned:
        raise PathConfinementError(f"Path cannot refer to the root directory itself: {rel_path!r}")

    parts = cleaned.split("/")
    for part in parts:
        if part in ("", ".", ".."):
            raise PathConfinementError(f"Invalid path segment in {rel_path!r}")
        if part in _FORBIDDEN_SEGMENTS:
            raise PathConfinementError(f"Access to internal directory {part!r} is forbidden: {rel_path!r}")

    return "/".join(parts)


def resolve_safe_path(
    project_root: str | os.PathLike[str],
    rel_path: str,
    must_be_file: bool = False,
) -> Path:
    """Resolve `rel_path` strictly inside `project_root`.

    Rejects lexical escapes, `.git`/`.kimun` segments, and symlinks whose
    `os.path.realpath` escapes `os.path.realpath(project_root)` or targets
    `.git`/`.kimun`. When `must_be_file=True`, rejects directories with
    `PathConfinementError` and raises `FileNotFoundError` when missing.
    """
    real_root = os.path.realpath(os.fspath(project_root))
    cleaned = normalize_rel_path(rel_path)

    candidate = os.path.join(real_root, *cleaned.split("/"))
    real_candidate = os.path.realpath(candidate)

    try:
        common = os.path.commonpath([real_root, real_candidate])
    except ValueError as exc:
        raise PathConfinementError(f"Path escapes project root: {rel_path!r}") from exc

    if common != real_root or real_candidate == real_root:
        raise PathConfinementError(f"Symlink or path escapes project root: {rel_path!r}")

    real_rel = os.path.relpath(real_candidate, real_root)
    real_parts = Path(real_rel).parts
    if any(part in _FORBIDDEN_SEGMENTS for part in real_parts):
        raise PathConfinementError(f"Resolved path enters forbidden internal directory: {rel_path!r}")

    if must_be_file:
        if os.path.isdir(real_candidate):
            raise PathConfinementError(f"Directory is not a readable file: {rel_path!r}")
        if not os.path.exists(real_candidate):
            raise FileNotFoundError(f"File does not exist: {rel_path!r}")
        if not os.path.isfile(real_candidate):
            raise PathConfinementError(f"Path is not a regular file: {rel_path!r}")

    return Path(real_candidate)


def classify_file_kind(rel_path: str) -> str:
    """Classify a relative path as `'markdown'`, `'clojure'`, or `'text'`."""
    suffix = Path(rel_path).suffix.lower()
    if suffix in _MARKDOWN_SUFFIXES:
        return "markdown"
    if suffix in _CLOJURE_SUFFIXES:
        return "clojure"
    return "text"
