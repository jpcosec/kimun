#!/usr/bin/env python3
"""Compare Kimun's TaskDoc reader output against SLDB's TaskDoc family extraction.

Separates pure normalization/extraction/diffing functions from temporary-copy
execution and subprocess I/O so every comparison invariant can be unit-tested
without touching SLDB_1 or spawning Babashka.
"""

from __future__ import annotations

import argparse
from collections import Counter
import json
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import sys
import tempfile
from typing import Any, Iterable


REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_SOURCE_ROOT = Path("/mnt/ssd/proyectos/SLDB_1/deskops")
DEFAULT_READERS_DIR = REPO_ROOT / "runs" / "subagents" / "2026-11-16-lectores-desk" / "readers"
DEFAULT_KIMUN_BIN = REPO_ROOT / "bin" / "kimun"
DEFAULT_POD_PATH = Path("/mnt/ssd/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter")
DEFAULT_MEMCAP_BIN = Path.home() / "bin" / "memcap"
DEFAULT_LOCK_FILE = Path("/tmp/kimun-bb.lock")
DEFAULT_SLDB_PYTHON = Path("/mnt/ssd/proyectos/SLDB_1/.venv/bin/python")
DEFAULT_OUT_DIR = REPO_ROOT / "runs" / "subagents" / "2026-11-25-comparar-taskdoc"

_LEADING_DOT_SLASH_RE = re.compile(r"^(?:\./)+")
_REF_RE = re.compile(r"^(?:doc:)?[A-Z][A-Za-z0-9]*:([^@\s]+)(?:@sha256:[0-9a-fA-F]+)?$")
_FENCE_RE = re.compile(r"---[ \t]*")

_SLDB_EXTRACT_CODE = r"""
import json
from pathlib import Path
import sys
import yaml

copy_root = Path(sys.argv[1])
store_dir = copy_root / ".sldb"

from deskops.models import TaskDoc
from deskops.models.task_types import TASK_TYPE_MODELS
from sldb.api import select_documents
from sldb.api.edges.edge_reading import model_type_of
from sldb.runtime.validation import extract_model_data

def resolve_model_cls(model_name, md_text):
    candidates = []
    model_yaml = store_dir / "core" / "models" / f"{model_name}.yaml"
    if model_yaml.is_file():
        meta = yaml.safe_load(model_yaml.read_text(encoding="utf-8")) or {}
        if isinstance(meta, dict) and meta.get("model_ref"):
            candidates.append(str(meta["model_ref"]))
    candidates.extend([f"deskops.models:{model_name}", f"deskops.models.task_types:{model_name}"])
    for ref in candidates:
        cls = model_type_of(ref, copy_root)
        if cls is not None:
            return cls
    normalized_md = md_text.replace("\r\n", "\n")
    if normalized_md.startswith("---\n"):
        parts = normalized_md.split("\n---\n", 1)
        if len(parts) == 2:
            fm = yaml.safe_load(parts[0][4:]) or {}
            if isinstance(fm, dict):
                tt = str(fm.get("task_type") or "").strip()
                if tt in TASK_TYPE_MODELS:
                    return TASK_TYPE_MODELS[tt]
    return TASK_TYPE_MODELS.get(model_name, TaskDoc)

records = []
if store_dir.exists():
    rows = select_documents(store_dir, {"model": "TaskDoc", "include_linked": False})
    for row in rows:
        rel_path = row["path"]
        doc_path = copy_root / rel_path
        if not doc_path.is_file():
            continue
        md_text = doc_path.read_text(encoding="utf-8")
        model_name = str(row.get("model") or "TaskDoc")
        cls = resolve_model_cls(model_name, md_text)
        extracted = extract_model_data(cls, md_text)
        records.append({
            "path": rel_path,
            "model": model_name,
            "id": extracted.get("id", ""),
            "depends_on": extracted.get("depends_on") or [],
            "current_node": extracted.get("current_node") or "",
        })
else:
    tasks_dir = copy_root / "desk" / "tasks"
    for doc_path in sorted(tasks_dir.rglob("task-*.md")):
        md_text = doc_path.read_text(encoding="utf-8")
        cls = resolve_model_cls("TaskDoc", md_text)
        extracted = extract_model_data(cls, md_text)
        records.append({
            "path": doc_path.relative_to(copy_root).as_posix(),
            "model": cls.__name__,
            "id": extracted.get("id", ""),
            "depends_on": extracted.get("depends_on") or [],
            "current_node": extracted.get("current_node") or "",
        })

print(json.dumps(records, ensure_ascii=False))
"""


# ---------------------------------------------------------------------------
# Pure normalization, extraction, and comparison functions
# ---------------------------------------------------------------------------

def normalize_rel_path(path: str) -> str:
    """Normalize a project-relative path to POSIX form without leading `./`."""
    posix = str(path).replace("\\", "/")
    return _LEADING_DOT_SLASH_RE.sub("", posix)


def is_task_path(path: str) -> bool:
    """Return True iff `path` matches `desk/tasks/**/task-*.md`."""
    norm = normalize_rel_path(path)
    parts = PurePosixPath(norm).parts
    return (
        len(parts) >= 3
        and parts[0] == "desk"
        and parts[1] == "tasks"
        and parts[-1].startswith("task-")
        and parts[-1].endswith(".md")
    )


def normalize_ref(value: Any) -> str:
    """Strip `doc:<Model>:`, `<Model>:`, and `@sha256:<hex>` like `desk.base/ref-id`.

    Examples:
        `RitualDoc:ritual-closeout` -> `ritual-closeout`
        `doc:TaskCodeDoc:task-x@sha256:abc` -> `task-x`
        `doc:TaskDoc:task-y` -> `task-y`
        `task-z` -> `task-z`
    """
    if value is None:
        return ""
    text = str(value).strip()
    if not text:
        return ""
    match = _REF_RE.fullmatch(text)
    return match.group(1) if match else text


def has_blank_line_in_frontmatter(text: str) -> bool:
    """Detect a blank line inside leading `--- ... ---` frontmatter (`cst.cljc` limit)."""
    normalized = text.replace("\r\n", "\n")
    lines = normalized.splitlines()
    if len(lines) < 3 or not _FENCE_RE.fullmatch(lines[0]):
        return False
    for idx in range(1, len(lines)):
        if _FENCE_RE.fullmatch(lines[idx]):
            if idx == 1:
                return False
            return any(not line.strip() for line in lines[1:idx])
    return False


def _unwrap_declare_read_data(read_json_data: dict[str, Any]) -> dict[str, Any]:
    if not isinstance(read_json_data, dict):
        raise TypeError("read_json_data must be a dict")
    if read_json_data.get("ok") is False:
        err = read_json_data.get("error") or {}
        raise ValueError(f"kimun declare read failed: {err.get('type')}: {err.get('message')}")
    data = read_json_data.get("data")
    if isinstance(data, dict):
        return data
    return read_json_data


def _prop_task_paths(prop: dict[str, Any]) -> list[str]:
    sources = prop.get("sources")
    if not isinstance(sources, list) or not sources:
        src = prop.get("source")
        sources = [src] if isinstance(src, dict) else []
    paths: list[str] = []
    seen: set[str] = set()
    for src in sources:
        if not isinstance(src, dict):
            continue
        raw_path = src.get("path")
        if not raw_path:
            continue
        norm = normalize_rel_path(str(raw_path))
        if is_task_path(norm) and norm not in seen:
            seen.add(norm)
            paths.append(norm)
    return paths


def extract_kimun_reading_errors(read_json_data: dict[str, Any]) -> dict[str, list[dict[str, Any]]]:
    """Extract `reading-errors` entries scoped to `desk/tasks/**/task-*.md`, keyed by path."""
    data = _unwrap_declare_read_data(read_json_data)
    errors_by_path: dict[str, list[dict[str, Any]]] = {}
    for err in data.get("reading-errors") or []:
        if not isinstance(err, dict):
            continue
        raw_path = err.get("path")
        if not raw_path:
            continue
        norm = normalize_rel_path(str(raw_path))
        if not is_task_path(norm):
            continue
        errors_by_path.setdefault(norm, []).append(dict(err))
    return {path: errors_by_path[path] for path in sorted(errors_by_path)}


def extract_kimun_tasks(read_json_data: dict[str, Any]) -> dict[str, dict[str, Any]]:
    """Extract `{path: {id, depends_on, current_node}}` from `declare read --format json`.

    Reads `read-propositions` emitted for `desk/tasks/**/task-*.md` (`desk.tasks`
    context or task relations `isa`, `depends-on`, `at-node`). Files that failed
    reading and appear only in `reading-errors` are excluded so comparison marks
    them as missing in Kimun.
    """
    data = _unwrap_declare_read_data(read_json_data)
    tasks: dict[str, dict[str, Any]] = {}

    for prop in data.get("read-propositions") or []:
        if not isinstance(prop, dict):
            continue
        ctx = prop.get("context")
        if ctx not in (None, "", "desk.tasks"):
            continue
        paths = _prop_task_paths(prop)
        if not paths:
            continue

        rel_full = str(prop.get("r") or "")
        rel_name = rel_full.rsplit("/", 1)[-1]
        a_term = (prop.get("a") or {}).get("term")
        b_term = (prop.get("b") or {}).get("term")

        for path in paths:
            entry = tasks.setdefault(path, {"id": "", "depends_on": set(), "current_node": ""})
            if rel_name == "isa" and b_term == "Task":
                entry["id"] = normalize_ref(a_term)
            elif rel_name == "depends-on":
                dep = normalize_ref(b_term)
                if dep:
                    entry["depends_on"].add(dep)
                if not entry["id"] and a_term:
                    entry["id"] = normalize_ref(a_term)
            elif rel_name == "at-node":
                node = normalize_ref(b_term)
                if node:
                    entry["current_node"] = node
                if not entry["id"] and a_term:
                    entry["id"] = normalize_ref(a_term)
            else:
                if not entry["id"] and a_term:
                    entry["id"] = normalize_ref(a_term)

    return {
        path: {
            "id": tasks[path]["id"],
            "depends_on": sorted(tasks[path]["depends_on"]),
            "current_node": tasks[path]["current_node"],
        }
        for path in sorted(tasks)
    }


def _normalize_depends_on(raw: Any) -> list[str]:
    if raw is None:
        return []
    if isinstance(raw, str):
        val = normalize_ref(raw)
        return [val] if val else []
    if isinstance(raw, (list, tuple, set, frozenset)):
        return sorted({normalize_ref(item) for item in raw if normalize_ref(item)})
    val = normalize_ref(raw)
    return [val] if val else []


def extract_sldb_tasks(sldb_data: Any) -> dict[str, dict[str, Any]]:
    """Normalize SLDB TaskDoc family records into `{path: {id, depends_on, current_node, model}}`.

    Accepts:
      - a list of record dicts (`{"path", "id", "depends_on", "current_node", "model"}`),
      - a dict with `"documents"` (list of records) or `"nodes"` (edge-index format),
      - a dict mapping `path -> record`.
    """
    raw_items: list[dict[str, Any]] = []
    if isinstance(sldb_data, list):
        raw_items = [item for item in sldb_data if isinstance(item, dict)]
    elif isinstance(sldb_data, dict):
        if isinstance(sldb_data.get("documents"), list):
            raw_items = [item for item in sldb_data["documents"] if isinstance(item, dict)]
        elif isinstance(sldb_data.get("nodes"), list):
            for node in sldb_data["nodes"]:
                if not isinstance(node, dict):
                    continue
                sem = node.get("semantics") or {}
                pay = node.get("payload") or {}
                raw_items.append({
                    "path": sem.get("path") or node.get("path"),
                    "model": sem.get("model") or node.get("node_type"),
                    "id": pay.get("id", sem.get("name", "")),
                    "depends_on": pay.get("depends_on") or [],
                    "current_node": pay.get("current_node") or "",
                })
        else:
            for path, record in sldb_data.items():
                if isinstance(record, dict):
                    raw_items.append({"path": record.get("path") or path, **record})
    else:
        raise TypeError("sldb_data must be a list or dict")

    tasks: dict[str, dict[str, Any]] = {}
    for item in raw_items:
        raw_path = item.get("path")
        if not raw_path:
            continue
        path = normalize_rel_path(str(raw_path))
        if not is_task_path(path):
            continue
        tasks[path] = {
            "id": normalize_ref(item.get("id", "")),
            "depends_on": _normalize_depends_on(item.get("depends_on")),
            "current_node": normalize_ref(item.get("current_node", "")),
            "model": str(item.get("model") or "TaskDoc"),
        }
    return {path: tasks[path] for path in sorted(tasks)}


def _normalize_comparable_task(record: dict[str, Any]) -> dict[str, Any]:
    out = {
        "id": normalize_ref(record.get("id", "")),
        "depends_on": _normalize_depends_on(record.get("depends_on")),
        "current_node": normalize_ref(record.get("current_node", "")),
    }
    if "model" in record and record["model"] is not None:
        out["model"] = str(record["model"])
    return out


def _task_field_differences(kimun_rec: dict[str, Any], sldb_rec: dict[str, Any]) -> dict[str, Any]:
    diffs: dict[str, Any] = {}
    if kimun_rec["id"] != sldb_rec["id"]:
        diffs["id"] = {"kimun": kimun_rec["id"], "sldb": sldb_rec["id"]}
    if kimun_rec["depends_on"] != sldb_rec["depends_on"]:
        k_set = set(kimun_rec["depends_on"])
        s_set = set(sldb_rec["depends_on"])
        diffs["depends_on"] = {
            "kimun": kimun_rec["depends_on"],
            "sldb": sldb_rec["depends_on"],
            "only_in_kimun": sorted(k_set - s_set),
            "only_in_sldb": sorted(s_set - k_set),
        }
    if kimun_rec["current_node"] != sldb_rec["current_node"]:
        diffs["current_node"] = {
            "kimun": kimun_rec["current_node"],
            "sldb": sldb_rec["current_node"],
        }
    return diffs


def compare_task_maps(
    kimun_tasks: dict[str, dict[str, Any]],
    sldb_tasks: dict[str, dict[str, Any]],
    blank_fm_paths: Iterable[str],
    reading_errors: dict[str, list[dict[str, Any]]] | None = None,
) -> dict[str, Any]:
    """Compare normalized Kimun and SLDB task maps and return `counts` and `diff`."""
    norm_kimun = {normalize_rel_path(p): _normalize_comparable_task(v) for p, v in kimun_tasks.items()}
    norm_sldb = {normalize_rel_path(p): _normalize_comparable_task(v) for p, v in sldb_tasks.items()}
    blank_fm_set = {normalize_rel_path(p) for p in blank_fm_paths}
    norm_errors = {
        normalize_rel_path(p): list(errs)
        for p, errs in (reading_errors or {}).items()
        if errs
    }

    missing_in_kimun_blank: list[dict[str, Any]] = []
    missing_in_kimun_other: list[dict[str, Any]] = []
    missing_in_sldb_blank: list[dict[str, Any]] = []
    missing_in_sldb_other: list[dict[str, Any]] = []
    field_mismatches_blank: list[dict[str, Any]] = []
    field_mismatches_other: list[dict[str, Any]] = []
    exact_matches = 0
    mismatch_field_counts = {"id": 0, "depends_on": 0, "current_node": 0}

    all_paths = sorted(set(norm_kimun) | set(norm_sldb))
    for path in all_paths:
        is_blank = path in blank_fm_set
        k_rec = norm_kimun.get(path)
        s_rec = norm_sldb.get(path)

        if k_rec is None and s_rec is not None:
            item: dict[str, Any] = {
                "path": path,
                "blank_frontmatter": is_blank,
                "sldb": s_rec,
            }
            if path in norm_errors:
                item["reading_errors"] = norm_errors[path]
            if is_blank:
                missing_in_kimun_blank.append(item)
            else:
                missing_in_kimun_other.append(item)
            continue

        if s_rec is None and k_rec is not None:
            item = {
                "path": path,
                "blank_frontmatter": is_blank,
                "kimun": k_rec,
            }
            if is_blank:
                missing_in_sldb_blank.append(item)
            else:
                missing_in_sldb_other.append(item)
            continue

        assert k_rec is not None and s_rec is not None
        diffs = _task_field_differences(k_rec, s_rec)
        if not diffs:
            exact_matches += 1
            continue

        for field_name in diffs:
            mismatch_field_counts[field_name] += 1
        item = {
            "path": path,
            "blank_frontmatter": is_blank,
            "mismatched_fields": list(diffs.keys()),
            "differences": diffs,
            "kimun": k_rec,
            "sldb": s_rec,
        }
        if is_blank:
            field_mismatches_blank.append(item)
        else:
            field_mismatches_other.append(item)

    model_counts = Counter(rec.get("model", "TaskDoc") for rec in norm_sldb.values())
    missing_in_kimun_total = len(missing_in_kimun_blank) + len(missing_in_kimun_other)
    missing_in_sldb_total = len(missing_in_sldb_blank) + len(missing_in_sldb_other)
    field_mismatches_total = len(field_mismatches_blank) + len(field_mismatches_other)
    blank_discrepancies = (
        len(missing_in_kimun_blank) + len(missing_in_sldb_blank) + len(field_mismatches_blank)
    )
    other_discrepancies = (
        len(missing_in_kimun_other) + len(missing_in_sldb_other) + len(field_mismatches_other)
    )

    counts = {
        "total_union": len(all_paths),
        "kimun_total": len(norm_kimun),
        "sldb_total": len(norm_sldb),
        "blank_frontmatter_total": len(blank_fm_set),
        "exact_matches": exact_matches,
        "missing_in_kimun": missing_in_kimun_total,
        "missing_in_kimun_blank_frontmatter": len(missing_in_kimun_blank),
        "missing_in_kimun_other": len(missing_in_kimun_other),
        "missing_in_sldb": missing_in_sldb_total,
        "missing_in_sldb_blank_frontmatter": len(missing_in_sldb_blank),
        "missing_in_sldb_other": len(missing_in_sldb_other),
        "field_mismatches": field_mismatches_total,
        "field_mismatches_blank_frontmatter": len(field_mismatches_blank),
        "field_mismatches_other": len(field_mismatches_other),
        "field_mismatch_by_field": mismatch_field_counts,
        "total_discrepancies": missing_in_kimun_total + missing_in_sldb_total + field_mismatches_total,
        "total_discrepancies_blank_frontmatter": blank_discrepancies,
        "total_discrepancies_other": other_discrepancies,
        "kimun_reading_errors": sum(len(v) for v in norm_errors.values()),
        "sldb_by_model": {k: model_counts[k] for k in sorted(model_counts)},
    }

    diff = {
        "missing_in_kimun": {
            "blank_frontmatter": missing_in_kimun_blank,
            "other": missing_in_kimun_other,
        },
        "missing_in_sldb": {
            "blank_frontmatter": missing_in_sldb_blank,
            "other": missing_in_sldb_other,
        },
        "field_mismatches": {
            "blank_frontmatter": field_mismatches_blank,
            "other": field_mismatches_other,
        },
        "kimun_reading_errors": [
            {"path": p, "errors": norm_errors[p]} for p in sorted(norm_errors)
        ],
        "blank_frontmatter_paths": sorted(blank_fm_set),
    }

    return {"counts": counts, "diff": diff}


# ---------------------------------------------------------------------------
# I/O and subprocess orchestration
# ---------------------------------------------------------------------------

def scan_blank_frontmatter_paths(copy_root: Path) -> list[str]:
    """Return sorted relative paths of `desk/tasks/**/task-*.md` having blank lines in frontmatter."""
    tasks_dir = copy_root / "desk" / "tasks"
    if not tasks_dir.is_dir():
        return []
    flagged: list[str] = []
    for path in sorted(tasks_dir.rglob("task-*.md")):
        if not path.is_file():
            continue
        text = path.read_text(encoding="utf-8")
        if has_blank_line_in_frontmatter(text):
            flagged.append(path.relative_to(copy_root).as_posix())
    return flagged


def prepare_temp_copy(source_root: Path, readers_dir: Path, tmp_dir: Path) -> None:
    """Copy `desk/` (and `.sldb/` if present) into `tmp_dir`, install readers, and commit."""
    source_desk = source_root / "desk"
    if not source_desk.is_dir():
        raise FileNotFoundError(f"Source desk directory not found: {source_desk}")
    shutil.copytree(source_desk, tmp_dir / "desk")

    source_sldb = source_root / ".sldb"
    if source_sldb.is_dir():
        shutil.copytree(source_sldb, tmp_dir / ".sldb")

    (tmp_dir / ".gitignore").write_text(".sldb/\n.sldb_cache/\n", encoding="utf-8")

    kimun_dir = tmp_dir / "kimun"
    kimun_dir.mkdir(parents=True, exist_ok=True)
    readers = sorted(readers_dir.glob("*.clj"))
    if not readers:
        raise FileNotFoundError(f"No .clj readers found in {readers_dir}")
    for clj in readers:
        shutil.copy2(clj, kimun_dir / clj.name)

    subprocess.run(["git", "init", "-q"], cwd=tmp_dir, check=True)
    subprocess.run(["git", "add", "-A"], cwd=tmp_dir, check=True)
    subprocess.run(
        ["git", "-c", "user.name=compare", "-c", "user.email=compare@local", "commit", "-qm", "copy"],
        cwd=tmp_dir,
        check=True,
    )


def run_kimun_declare_read(
    tmp_dir: Path,
    kimun_bin: Path,
    pod_path: Path,
    memcap_bin: Path,
    lock_file: Path,
) -> dict[str, Any]:
    """Run `bin/kimun declare read --format json` inside `tmp_dir` with flock + memcap."""
    cmd = [
        "flock",
        str(lock_file),
        "env",
        f"KIMUN_POD={pod_path}",
        str(memcap_bin),
        "3",
        str(kimun_bin),
        "declare",
        "read",
        "--format",
        "json",
    ]
    proc = subprocess.run(cmd, cwd=tmp_dir, capture_output=True, text=True, check=False)
    if proc.returncode != 0:
        raise RuntimeError(
            f"kimun declare read failed (exit {proc.returncode}): {proc.stderr.strip() or proc.stdout.strip()}"
        )
    return json.loads(proc.stdout)


def read_sldb_task_records(copy_root: Path, sldb_python: Path) -> list[dict[str, Any]]:
    """Invoke `sldb_python` read-only on `copy_root` to extract TaskDoc family payloads."""
    if not sldb_python.is_file():
        raise FileNotFoundError(f"SLDB Python interpreter not found: {sldb_python}")
    proc = subprocess.run(
        [str(sldb_python), "-c", _SLDB_EXTRACT_CODE, str(copy_root)],
        cwd=copy_root,
        capture_output=True,
        text=True,
        check=False,
    )
    if proc.returncode != 0:
        raise RuntimeError(
            f"SLDB extraction failed (exit {proc.returncode}): {proc.stderr.strip() or proc.stdout.strip()}"
        )
    return json.loads(proc.stdout)


def run_comparison(
    *,
    source_root: Path = DEFAULT_SOURCE_ROOT,
    readers_dir: Path = DEFAULT_READERS_DIR,
    kimun_bin: Path = DEFAULT_KIMUN_BIN,
    pod_path: Path = DEFAULT_POD_PATH,
    memcap_bin: Path = DEFAULT_MEMCAP_BIN,
    lock_file: Path = DEFAULT_LOCK_FILE,
    sldb_python: Path = DEFAULT_SLDB_PYTHON,
    out_dir: Path | None = None,
) -> dict[str, Any]:
    """Execute the full Kimun vs SLDB TaskDoc comparison on an isolated temp copy."""
    tmp_dir = Path(tempfile.mkdtemp(prefix="kimun-deskops-cmp-"))
    try:
        prepare_temp_copy(source_root, readers_dir, tmp_dir)
        blank_fm_paths = scan_blank_frontmatter_paths(tmp_dir)
        kimun_json = run_kimun_declare_read(tmp_dir, kimun_bin, pod_path, memcap_bin, lock_file)
        kimun_tasks = extract_kimun_tasks(kimun_json)
        reading_errors = extract_kimun_reading_errors(kimun_json)
        sldb_records = read_sldb_task_records(tmp_dir, sldb_python)
        sldb_tasks = extract_sldb_tasks(sldb_records)
        result = compare_task_maps(
            kimun_tasks,
            sldb_tasks,
            blank_fm_paths,
            reading_errors=reading_errors,
        )
        summary = (kimun_json.get("data") or {}).get("summary") or {}
        result["counts"]["kimun_declare_read_summary"] = summary
        if out_dir is not None:
            out_dir.mkdir(parents=True, exist_ok=True)
            (out_dir / "counts.json").write_text(
                json.dumps(result["counts"], indent=2, ensure_ascii=False) + "\n",
                encoding="utf-8",
            )
            (out_dir / "diff.json").write_text(
                json.dumps(result["diff"], indent=2, ensure_ascii=False) + "\n",
                encoding="utf-8",
            )
        return result
    finally:
        shutil.rmtree(tmp_dir)


def _parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Compare Kimun TaskDoc reader propositions against SLDB TaskDoc extraction."
    )
    parser.add_argument("--source-root", type=Path, default=DEFAULT_SOURCE_ROOT)
    parser.add_argument("--readers-dir", type=Path, default=DEFAULT_READERS_DIR)
    parser.add_argument("--kimun-bin", type=Path, default=DEFAULT_KIMUN_BIN)
    parser.add_argument("--pod-path", type=Path, default=DEFAULT_POD_PATH)
    parser.add_argument("--memcap-bin", type=Path, default=DEFAULT_MEMCAP_BIN)
    parser.add_argument("--lock-file", type=Path, default=DEFAULT_LOCK_FILE)
    parser.add_argument("--sldb-python", type=Path, default=DEFAULT_SLDB_PYTHON)
    parser.add_argument("--out-dir", type=Path, default=DEFAULT_OUT_DIR)
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    """CLI entrypoint."""
    args = _parse_args(argv)
    result = run_comparison(
        source_root=args.source_root,
        readers_dir=args.readers_dir,
        kimun_bin=args.kimun_bin,
        pod_path=args.pod_path,
        memcap_bin=args.memcap_bin,
        lock_file=args.lock_file,
        sldb_python=args.sldb_python,
        out_dir=args.out_dir,
    )
    print(json.dumps(result["counts"], indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
