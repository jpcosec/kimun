#!/usr/bin/env python3
"""Compare kimun's reading of a synthetic deskops desk against sldb's store and edge index (E1).

The desk is generated from nothing under /dev/shm by the deskops library itself
(`scripts/deskops_synthetic_desk.py`): no real desk, `.sldb/` or project document is read.
On it, sldb builds its store and edge index and kimun runs the readers of
`scripts/deskops_readers/` (`declare read`). The comparison covers every document class sldb
tracks, the fields that hold references, and every edge sldb indexes for those documents; each
difference carries a category (reader gap, sldb artifact, out of profile, real kimun bug, or
unexplained). The TaskDoc comparison of 2026-11-25 still runs as one part.

Pure normalization/extraction/diffing functions are separate from the generation and subprocess
I/O so every comparison invariant can be unit-tested without spawning Babashka.
"""

from __future__ import annotations

import argparse
from collections import Counter
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import sys
import tempfile
from typing import Any, Iterable


REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_DESKOPS_REPO = Path("/home/jp/proyectos/SLDB_1/deskops")  # its code only: `git archive HEAD deskops`
DEFAULT_READERS_DIR = REPO_ROOT / "scripts" / "deskops_readers"
DEFAULT_KIMUN_BIN = REPO_ROOT / "bin" / "kimun"
DEFAULT_POD_PATH = Path(os.environ.get("KIMUN_POD") or "/home/jp/proyectos/kimun/pods/treesitter/target/release/pod-kimun-treesitter")
DEFAULT_MEMCAP_BIN = Path.home() / "bin" / "memcap"
DEFAULT_LOCK_FILE = Path("/tmp/kimun-bb.lock")
DEFAULT_SLDB_PYTHON = Path("/home/jp/proyectos/SLDB_1/sldb/.venv/bin/python")

_LEADING_DOT_SLASH_RE = re.compile(r"^(?:\./)+")
_REF_RE = re.compile(r"^(?:doc:)?[A-Z][A-Za-z0-9]*:([^@\s]+)(?:@sha256:[0-9a-fA-F]+)?$")
_FENCE_RE = re.compile(r"---[ \t]*")

_SLDB_GRAPH_CODE = r"""
import json
from collections import Counter
from pathlib import Path
import sys
import yaml

copy_root = Path(sys.argv[1])
store_dir = copy_root / ".sldb"

from sldb.api import load_edge_index, select_documents
from sldb.api.edges.edge_reading import model_type_of
from sldb.store.semantic_tags import flatten_model_semantics

DOC = "sldb://document/"
SEC = "sldb://section/"
TAG = "sldb://semantic_tag/"
RT = "sldb://relation_type/"

def front(path):
    text = (copy_root / path).read_text(encoding="utf-8").replace("\r\n", "\n")
    if not text.startswith("---\n"):
        return {}
    parts = text[4:].split("\n---\n", 1)
    if len(parts) != 2:
        return {}
    try:
        data = yaml.safe_load(parts[0]) or {}
    except Exception:
        return {}
    return data if isinstance(data, dict) else {}

store_yaml = yaml.safe_load((store_dir / "store.yaml").read_text(encoding="utf-8")) or {}
model_refs = {m["name"]: m.get("model_ref") for m in store_yaml.get("models") or []}
includes = []
for inc in store_yaml.get("include") or []:
    if inc.get("glob"):
        includes.append({"model": inc["model"], "glob": inc["glob"]})
    for p in inc.get("paths") or []:
        includes.append({"model": inc["model"], "path": p if isinstance(p, str) else p.get("path")})

model_cls = {}
model_tags = {}
ref_fields = {}
reference_models = {}
for name, ref in model_refs.items():
    cls = model_type_of(ref, copy_root) if ref else None
    model_cls[name] = cls
    model_tags[name] = sorted(flatten_model_semantics(cls)) if cls is not None else []
    if cls is not None:
        fields = list(getattr(cls, "__references__", None) or [])
        fields += list((getattr(cls, "__containment__", None) or {}).keys())
        ref_fields[name] = sorted(set(fields))
        reference_models[name] = {k: list(v) for k, v in (getattr(cls, "__reference_models__", None) or {}).items()}

ix = load_edge_index(store_dir, include_linked=False)
rows = select_documents(store_dir, {"include_linked": False})

documents = []
for row in rows:
    node = ix.nodes.get(DOC + row["export_id"])
    payload = dict(node.payload) if node is not None and node.payload else front(row["path"])
    documents.append({
        "export_id": row["export_id"],
        "model": row["model"],
        "name": row["name"],
        "path": row["path"],
        "indexed": node is not None,
        "payload": {k: v for k, v in payload.items() if isinstance(v, (str, list, int, float, bool)) or v is None},
    })

by_export = {d["export_id"]: d for d in documents}

def ref_of(node_id):
    for prefix, kind in ((DOC, "document"), (SEC, "section"), (TAG, "semantic_tag"), (RT, "relation_type")):
        if node_id.startswith(prefix):
            return kind, node_id[len(prefix):]
    rest = node_id.split("://", 1)[-1]
    return rest.split("/", 1)[0], rest

doc_edges = []
tagged = {}
sections = {}
other = Counter()
for e in ix.edges:
    sk, sv = ref_of(e.source)
    tk, tv = ref_of(e.target)
    md = e.metadata or {}
    if sk == "document" and tk == "document":
        s = by_export.get(sv) or {}
        t = by_export.get(tv) or {}
        doc_edges.append({
            "relation": e.relation, "field": md.get("field") or "", "origin": md.get("origin") or "",
            "relation_doc": md.get("relation_doc") or "",
            "source": sv, "source_model": s.get("model") or sv.split(":", 1)[0], "source_name": s.get("name") or sv.split(":", 1)[-1], "source_path": s.get("path") or "",
            "target": tv, "target_model": t.get("model") or tv.split(":", 1)[0], "target_name": t.get("name") or tv.split(":", 1)[-1], "target_path": t.get("path") or "",
        })
    elif e.relation == "tagged_as" and sk == "document":
        tagged.setdefault(sv, []).append(tv)
    elif e.relation == "has_section" and sk == "document" and tk == "section":
        node = ix.nodes.get(e.target)
        crumbs = (node.semantics or {}).get("breadcrumbs") if node is not None else None
        sections.setdefault(sv, []).append(" > ".join(crumbs) if crumbs else tv.split("#", 1)[-1])
    else:
        other[(e.relation, sk, tk)] += 1

try:
    from deskops.models.task_types import TASK_TYPE_MODELS
    task_type_models = {str(k): v.__name__ for k, v in TASK_TYPE_MODELS.items()}
except Exception:
    task_type_models = {}

relation_types = sorted(v for k, v in (ref_of(i) for i in ix.nodes) if k == "relation_type")
unresolved = [{"source": u.source, "model": u.model, "field": u.field, "target": u.target, "reason": u.reason, "source_path": u.source_path}
              for u in ix.unresolved_references]

print(json.dumps({
    "documents": documents,
    "doc_edges": doc_edges,
    "tagged": {k: sorted(v) for k, v in tagged.items()},
    "sections": sections,
    "relation_types": relation_types,
    "unresolved": unresolved,
    "other_edges": [{"relation": r, "source_kind": s, "target_kind": t, "count": n} for (r, s, t), n in sorted(other.items())],
    "model_tags": model_tags,
    "task_type_models": task_type_models,
    "reference_models": reference_models,
    "ref_fields": ref_fields,
    "includes": includes,
    "links": store_yaml.get("links") or [],
    "problems": list(ix.problems),
    "stale": list(ix.stale),
}, ensure_ascii=False, default=str))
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
        a_raw, b_raw = prop.get("a"), prop.get("b")
        a_term = a_raw.get("term") if isinstance(a_raw, dict) else a_raw
        b_term = b_raw.get("term") if isinstance(b_raw, dict) else b_raw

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
# E1: every class of the desk and every edge sldb indexes for it (pure)
# ---------------------------------------------------------------------------

# sldb model -> the kimun class its reader declares (`isa id Class`). The task family is one
# kimun class; its sldb model is checked apart, through `has-type` and deskops' task types.
CLASS_MAP: dict[str, str] = {
    "AtomDoc": "Atom",
    "AtomAdrDoc": "AtomAdr",
    "CrossroadDoc": "Crossroad",
    "BoardDoc": "Board",
    "InboxNoteDoc": "InboxNote",
    "MaterializationContractDoc": "Materialization",
    "PillDoc": "Pill",
    "RepositoryDoc": "Repository",
    "ReviewDoc": "Review",
    "RitualDoc": "Ritual",
    "RoleDoc": "Role",
    "RuleDoc": "LifecycleRule",
    "RunDoc": "Run",
    "RuntimeProfileDoc": "Runtime",
    "ViewDoc": "View",
    "RelationDoc": "LifecycleRelation",
    "RelationTypeDoc": "RelationType",
    "TaskDoc": "Task",
    "TaskCodeDoc": "Task",
    "TaskDocsDoc": "Task",
    "TaskDebugDoc": "Task",
    "TaskRefactorDoc": "Task",
    "TaskDecisionDoc": "Task",
    "TaskAggregateDoc": "Task",
    "TaskExternalDoc": "Task",
}

# (sldb model or "*", field that holds a reference) -> kimun relation the reader emits for it.
FIELD_RELATIONS: dict[tuple[str, str], str] = {
    ("BoardDoc", "tasks"): "has-tasks",
    ("BoardDoc", "pills"): "has-pills",
    ("BoardDoc", "rituals"): "has-rituals",
    # The composed field renders the tasks the Board contains: same pairs as `tasks`.
    ("BoardDoc", "task_summaries"): "has-tasks",
    ("AtomAdrDoc", "supersedes"): "adr-supersedes",
    ("AtomAdrDoc", "partial_supersedes"): "adr-partially-supersedes",
    ("RelationDoc", "source_id"): "relation-source",
    ("RelationDoc", "target_id"): "relation-target",
    ("*", "depends_on"): "depends-on",
    ("*", "current_node"): "at-node",
    ("*", "atoms"): "uses",
    ("*", "pills"): "has-pill",
    ("*", "inherits_from"): "inherits-from",
    ("*", "references"): "cites",
    ("*", "subject"): "has-subject",
    ("*", "task_id"): "run-of-task",
    ("*", "role_id"): "run-by-role",
    ("*", "notation"): "has-notation",
}

CATEGORIES = ("reader gap", "sldb artifact", "out of profile", "real kimun bug", "unexplained")

# The explanation of each kind of difference that the comparison classifies by rule. A
# difference no rule explains is "unexplained" and must be investigated, never hidden.
EXPLANATIONS: dict[str, tuple[str, str]] = {
    "kimun_doc_outside_sldb_include": (
        "out of profile",
        "kimun reads the file by its glob; sldb's store.yaml includes no rule that reaches it, so it is not a document of the sldb store",
    ),
    "kimun_doc_untracked_in_sldb": (
        "sldb artifact",
        "store.yaml lists this model's documents one path at a time (or by a glob that reaches the file) and this file is not tracked; kimun reads it by glob",
    ),
    "edge_bare_id_not_indexed": (
        "sldb artifact",
        "the field is in `__references__` without `__reference_models__` and holds a bare id; sldb indexes an edge only for `Model:id`, a path or a field with allowed models, so it indexes none (and reports none unresolved); kimun's proposition names the same tracked document",
    ),
    "tag_dropped_by_model_validator": (
        "out of profile",
        "the file carries the tag; deskops' pydantic validator (`canonical_tags`) drops a flat `ns:value` tag that restates a model tag before sldb indexes it. A validator SHACL does not express is a Ring 1 dialect (E2); kimun reads the file as written",
    ),
    "edge_target_by_file_stem": (
        "reader gap",
        "the field holds the path of a tracked document whose id is not its file name (`desk/rituals/phase.md` is `ritual-phase`); the reader reduces the path to its file name, so kimun's proposition names a term that is not the document's id, while sldb resolves the path to the document",
    ),
    "edge_target_unresolved": (
        "sldb artifact",
        "the field names a document that is not in the store (sldb lists it in `edges unresolved` and indexes no edge); kimun keeps the claim as written",
    ),
    "edge_target_not_a_document": (
        "sldb artifact",
        "the value is not the id or path of a tracked document (a URL, a file, a plan); sldb indexes only document-to-document edges, kimun keeps the value",
    ),
    "tag_from_model_semantics": (
        "out of profile",
        "sldb copies the model's `__semantics__` (and its representation tags) onto every document; in kimun that is a fact of the class (rdfs:subClassOf / SKOS), compiled in E2, not of each document",
    ),
    "section_tagged_as": (
        "out of profile",
        "sldb copies the document's tags onto each of its sections; kimun does not repeat a document's tags per section",
    ),
    "model_level_edge": (
        "out of profile",
        "an edge between models, fields, tags or stores, from the pydantic classes and store.yaml: the E2 compilers (pydantic -> Ring 1, store.yaml -> package) produce it, not the reading of documents",
    ),
}


def kimun_value(term_or_literal: Any) -> str:
    """The text of a kimun proposition side: `{"term": t}` -> t, a literal -> its string."""
    if isinstance(term_or_literal, dict):
        if "term" in term_or_literal:
            return str(term_or_literal["term"])
        if "value" in term_or_literal:
            return str(term_or_literal["value"])
        return json.dumps(term_or_literal, sort_keys=True, ensure_ascii=False)
    if term_or_literal is None:
        return ""
    return str(term_or_literal)


def canonical_ref(value: Any) -> str:
    """`normalize_ref`, and a Markdown path reduced to its file name without `.md`."""
    text = normalize_ref(value)
    if text.endswith(".md"):
        text = PurePosixPath(text).name[:-3]
    return text


def kimun_propositions(read_json_data: dict[str, Any]) -> list[dict[str, Any]]:
    """`[{rel, a, b, context, paths}]` from `declare read --format json` (relation by short name)."""
    data = _unwrap_declare_read_data(read_json_data)
    out: list[dict[str, Any]] = []
    for prop in data.get("read-propositions") or []:
        if not isinstance(prop, dict):
            continue
        sources = prop.get("sources")
        if not isinstance(sources, list) or not sources:
            src = prop.get("source")
            sources = [src] if isinstance(src, dict) else []
        paths = sorted({normalize_rel_path(str(s["path"])) for s in sources if isinstance(s, dict) and s.get("path")})
        out.append({
            "rel": str(prop.get("r") or "").rsplit("/", 1)[-1],
            "a": kimun_value(prop.get("a")),
            "b": kimun_value(prop.get("b")),
            "context": prop.get("context") or "",
            "paths": paths,
        })
    return out


def _by_path(props: list[dict[str, Any]]) -> dict[str, list[dict[str, Any]]]:
    index: dict[str, list[dict[str, Any]]] = {}
    for p in props:
        for path in p["paths"]:
            index.setdefault(path, []).append(p)
    return index


def field_relation(model: str, field: str) -> str | None:
    """The kimun relation the readers emit for `field` of `model`, or None."""
    return FIELD_RELATIONS.get((model, field)) or FIELD_RELATIONS.get(("*", field))


def _as_list(value: Any) -> list[Any]:
    if value is None:
        return []
    if isinstance(value, (list, tuple)):
        return [v for v in value if v not in (None, "")]
    if isinstance(value, str) and not value.strip():
        return []
    return [value]


def _matches_include(path: str, includes: list[dict[str, Any]]) -> bool:
    from fnmatch import fnmatchcase

    for inc in includes:
        if inc.get("path") and normalize_rel_path(inc["path"]) == path:
            return True
        if inc.get("glob") and fnmatchcase(path, normalize_rel_path(inc["glob"])):
            return True
    return False


def _bare_id_not_indexed(model: str, field: str, raw: Any, target: str, sldb: dict[str, Any]) -> bool:
    """Whether sldb skips `target` in `field` because it is a bare id with no allowed models."""
    allowed = ((sldb.get("reference_models") or {}).get(model) or {}).get(field)
    if allowed:
        return False
    for value in _as_list(raw):
        text = str(value).strip()
        if canonical_ref(text) == target:
            return ":" not in text and "/" not in text and not text.endswith(".md")
    return False


def restates_model_tag(tag: str, model_tags: Iterable[str]) -> bool:
    """A flat `ns:value` tag that says what a dotted model tag (`ns.value…`) already says."""
    namespace, colon, value = str(tag).partition(":")
    if not colon or not namespace or not value:
        return False
    dotted = f"{namespace}.{value}".replace("-", "_")
    return any(t.replace("-", "_") == dotted or t.replace("-", "_").startswith(dotted + ".") for t in model_tags)


def _diff(kind: str, path: str, detail: dict[str, Any], *, category: str | None = None, explanation: str | None = None) -> dict[str, Any]:
    cat, why = EXPLANATIONS.get(kind, (category or "unexplained", explanation or ""))
    return {"kind": kind, "path": path, "category": category or cat, "explanation": explanation or why, **detail}


def compare_desk(
    sldb: dict[str, Any],
    props: list[dict[str, Any]],
    *,
    explained: dict[str, dict[str, Any]] | None = None,
) -> dict[str, Any]:
    """Compare sldb's documents, relation fields and edge index against kimun's readings.

    `sldb` is what `_SLDB_GRAPH_CODE` prints; `props` is `kimun_propositions`. `explained`
    maps a difference key (`"<kind>|<path>|<detail>"`) to `{"category", "explanation"}` for
    the differences an investigation explained one by one. Returns `{"classes", "edges",
    "differences", "other_edges", "totals"}`.
    """
    explained = explained or {}
    documents = sldb.get("documents") or []
    includes = sldb.get("includes") or []
    task_type_models = sldb.get("task_type_models") or {}
    model_tags = sldb.get("model_tags") or {}
    unresolved = {
        (normalize_rel_path(u.get("source_path") or ""), u.get("field") or "", canonical_ref(u.get("target")))
        for u in sldb.get("unresolved") or []
    }
    by_path = _by_path(props)
    doc_names = {canonical_ref(d["name"]) for d in documents} | {canonical_ref(d["path"]) for d in documents}
    # a document whose file name is not its name: the stem a path reduces to -> the name sldb resolves
    name_by_stem = {
        canonical_ref(d["path"]): canonical_ref(d["name"])
        for d in documents
        if canonical_ref(d["path"]) != canonical_ref(d["name"])
    }

    differences: list[dict[str, Any]] = []

    def add(kind: str, path: str, detail: dict[str, Any], **kw: Any) -> dict[str, Any]:
        item = _diff(kind, path, detail, **kw)
        key = f"{kind}|{path}|{json.dumps(detail, sort_keys=True, ensure_ascii=False)}"
        if key in explained:
            item["category"] = explained[key]["category"]
            item["explanation"] = explained[key]["explanation"]
        item["key"] = key
        differences.append(item)
        return item

    # --- documents per class -------------------------------------------------------------
    classes: dict[str, dict[str, Any]] = {}
    sldb_paths: set[str] = set()
    kimun_class_of: dict[str, set[str]] = {}
    kimun_id_of: dict[str, set[str]] = {}
    kimun_classes = set(CLASS_MAP.values())
    for p in props:
        if p["rel"] == "isa" and p["b"] in kimun_classes:
            for path in p["paths"]:
                kimun_class_of.setdefault(path, set()).add(p["b"])
                kimun_id_of.setdefault(path, set()).add(p["a"])

    def row(model: str) -> dict[str, Any]:
        return classes.setdefault(model, {"model": model, "kimun_class": CLASS_MAP.get(model, ""), "sldb": 0, "kimun": 0, "matches": 0, "differences": 0})

    for d in sorted(documents, key=lambda x: (x["model"], x["path"])):
        model, path = d["model"], normalize_rel_path(d["path"])
        sldb_paths.add(path)
        r = row(model)
        r["sldb"] += 1
        want = CLASS_MAP.get(model)
        got = kimun_class_of.get(path, set())
        payload = d.get("payload") or {}
        if not got:
            add("doc_missing_in_kimun", path, {"model": model, "kimun_class": want})
            r["differences"] += 1
            continue
        r["kimun"] += 1
        problems = []
        if want not in got:
            problems.append(add("doc_class_differs", path, {"model": model, "kimun_class": want, "kimun": sorted(got)}))
        ids = {canonical_ref(d["name"]), canonical_ref(payload.get("id")), canonical_ref(payload.get("name"))} - {""}
        if not (kimun_id_of.get(path, set()) & ids):
            problems.append(add("doc_identity_differs", path, {"model": model, "sldb": sorted(ids), "kimun": sorted(kimun_id_of.get(path, set()))}))
        if want == "Task":
            types = sorted({p["b"] for p in by_path.get(path, []) if p["rel"] == "has-type"})
            typed = sorted({task_type_models.get(t, "") for t in types} - {""})
            if typed != [model]:
                problems.append(add("task_model_differs", path, {"model": model, "kimun_task_type": types, "kimun_model": typed}))
        if problems:
            r["differences"] += 1
        else:
            r["matches"] += 1

    for path in sorted(kimun_class_of):
        if path in sldb_paths:
            continue
        kclasses = sorted(kimun_class_of[path])
        inv = sorted({m for m, c in CLASS_MAP.items() if c in kclasses and not m.startswith("Task")} or {"TaskDoc"})
        model = inv[0] if len(inv) == 1 else "/".join(inv)
        r = row(model)
        r["kimun"] += 1
        r["differences"] += 1
        listed = {i["model"] for i in includes if i.get("path")}
        untracked = _matches_include(path, includes) or any(m in listed for m in inv)
        kind = "kimun_doc_untracked_in_sldb" if untracked else "kimun_doc_outside_sldb_include"
        add(kind, path, {"kimun_class": kclasses})

    # --- relation fields (payload values) and edges --------------------------------------
    edges: dict[str, dict[str, Any]] = {}

    def erow(relation: str, model: str, field: str) -> dict[str, Any]:
        key = f"{relation}|{model}|{field}"
        return edges.setdefault(key, {"relation": relation, "source_model": model, "field": field, "kimun_relation": "", "sldb": 0, "kimun": 0, "matches": 0, "differences": 0})

    doc_by_path = {normalize_rel_path(d["path"]): d for d in documents}

    def _sldb_ref(value: Any) -> str:
        """A field value of sldb's payload, named as sldb resolves it: a value that is a project
        path of a known document (`desk/rituals/phase.md`) is that document's name (`ritual-phase`),
        not the file stem `phase` the path reduces to."""
        doc = doc_by_path.get(normalize_rel_path(normalize_ref(value)))
        if doc is not None and isinstance(doc.get("name"), str):
            return canonical_ref(doc["name"])
        return canonical_ref(value)
    edges_by_source: dict[tuple[str, str], set[str]] = {}
    for e in sldb.get("doc_edges") or []:
        if e.get("origin") == "relation_doc":
            continue
        rel = field_relation(e["source_model"], e.get("field") or "")
        if rel is None:
            continue
        edges_by_source.setdefault((normalize_rel_path(e["source_path"]), e.get("field") or ""), set()).add(canonical_ref(e["target_name"]))

    observed_fields: dict[str, set[str]] = {}
    for m, fields in (sldb.get("ref_fields") or {}).items():
        observed_fields.setdefault(m, set()).update(fields)
    for e in sldb.get("doc_edges") or []:
        if e.get("field"):
            observed_fields.setdefault(e["source_model"], set()).add(e["field"])
    for u in sldb.get("unresolved") or []:
        if u.get("field") and u.get("model"):
            observed_fields.setdefault(u["model"], set()).add(u["field"])

    for path, d in sorted(doc_by_path.items()):
        model = d["model"]
        payload = d.get("payload") or {}
        kprops = by_path.get(path, [])
        for field in sorted(observed_fields.get(model, set())):
            rel = field_relation(model, field)
            if rel is None:
                add("field_without_kimun_relation", path, {"model": model, "field": field})
                continue
            src_val = payload.get(field)
            if field == "task_summaries":
                continue  # composed: rendered from `tasks`, checked as the `composes` edge below
            sldb_vals = sorted({_sldb_ref(v) for v in _as_list(src_val)} - {""})
            kim_vals = sorted({canonical_ref(p["b"]) for p in kprops if p["rel"] == rel} - {""})
            r = erow("field", model, field)
            r["kimun_relation"] = rel
            r["sldb"] += len(sldb_vals)
            r["kimun"] += len(kim_vals)
            both = set(sldb_vals) & set(kim_vals)
            r["matches"] += len(both)
            only_s = sorted(set(sldb_vals) - both)
            only_k = sorted(set(kim_vals) - both)
            if only_s or only_k:
                r["differences"] += len(only_s) + len(only_k)
                # the field holds paths of tracked documents and the reader named their file stems:
                # the same reader gap the edge row reports, not an unexplained value
                stems = {name_by_stem.get(t) for t in only_k}
                stem_gap = bool(only_s) and bool(only_k) and None not in stems and stems == set(only_s)
                add("field_values_differ", path, {"model": model, "field": field, "relation": rel, "only_sldb": only_s, "only_kimun": only_k},
                    **(EXPLANATIONS.get("edge_target_by_file_stem") and {"category": "reader gap", "explanation": EXPLANATIONS["edge_target_by_file_stem"][1]} if stem_gap else {}))
            # the edges sldb indexed for this field, against the same kimun values
            if field in ("source_id", "target_id"):
                continue
            er = erow("references" if model != "BoardDoc" else "contains", model, field)
            er["kimun_relation"] = rel
            indexed = edges_by_source.get((path, field), set())
            er["sldb"] += len(indexed)
            er["kimun"] += len(kim_vals)
            got = indexed & set(kim_vals)
            er["matches"] += len(got)
            only_indexed = indexed - set(kim_vals)
            only_kimun = set(kim_vals) - indexed
            # the same document, named by sldb with its id and by the reader with its file name
            by_stem = {t: name_by_stem[t] for t in only_kimun if name_by_stem.get(t) in only_indexed}
            for t, name in sorted(by_stem.items()):
                er["differences"] += 1
                add("edge_target_by_file_stem", path, {"model": model, "field": field, "relation": rel, "kimun": t, "sldb": name})
            for t in sorted(only_indexed - set(by_stem.values())):
                er["differences"] += 1
                add("edge_missing_in_kimun", path, {"model": model, "field": field, "relation": rel, "target": t})
            for t in sorted(only_kimun - set(by_stem)):
                er["differences"] += 1
                if (path, field, t) in unresolved:
                    add("edge_target_unresolved", path, {"model": model, "field": field, "target": t})
                elif t not in doc_names:
                    add("edge_target_not_a_document", path, {"model": model, "field": field, "target": t})
                elif _bare_id_not_indexed(model, field, src_val, t, sldb):
                    add("edge_bare_id_not_indexed", path, {"model": model, "field": field, "target": t})
                else:
                    add("edge_only_in_kimun", path, {"model": model, "field": field, "relation": rel, "target": t})

    # composes: the Board renders each contained task; the pair must be one kimun has-tasks
    for e in sldb.get("doc_edges") or []:
        if e["relation"] != "composes":
            continue
        rel = field_relation(e["source_model"], e.get("field") or "") or ""
        r = erow("composes", e["source_model"], e.get("field") or "")
        r["kimun_relation"] = rel
        r["sldb"] += 1
        src = normalize_rel_path(e["source_path"])
        t = canonical_ref(e["target_name"])
        if any(p["rel"] == rel and canonical_ref(p["b"]) == t for p in by_path.get(src, [])):
            r["kimun"] += 1
            r["matches"] += 1
        else:
            r["differences"] += 1
            add("edge_missing_in_kimun", src, {"model": e["source_model"], "field": e.get("field"), "relation": rel, "target": t})

    # edges a RelationDoc declares: (R A B) in kimun, R from the relation type's name
    rel_props = {(p["rel"], canonical_ref(p["a"]), canonical_ref(p["b"])) for p in props}
    for e in sldb.get("doc_edges") or []:
        if e.get("origin") != "relation_doc":
            continue
        rel = e["relation"].replace("_", "-")
        r = erow(e["relation"], e["source_model"], "")
        r["kimun_relation"] = rel
        r["sldb"] += 1
        key = (rel, canonical_ref(e["source_name"]), canonical_ref(e["target_name"]))
        if key in rel_props:
            r["kimun"] += 1
            r["matches"] += 1
        else:
            r["differences"] += 1
            add("edge_missing_in_kimun", e.get("relation_doc") or "", {"relation": e["relation"], "source": key[1], "target": key[2]})

    # tagged_as: the document's own `tags` against kimun `tagged`; the rest sldb derives
    model_derived: dict[str, int] = {}
    for path, d in sorted(doc_by_path.items()):
        if not d.get("indexed"):
            continue
        model = d["model"]
        payload = d.get("payload") or {}
        own = {str(t) for t in _as_list(payload.get("tags"))}
        sldb_tags = set((sldb.get("tagged") or {}).get(d["export_id"], []))
        kim = {p["b"] for p in by_path.get(path, []) if p["rel"] == "tagged"}
        r = erow("tagged_as", model, "tags")
        r["kimun_relation"] = "tagged"
        own_indexed = sldb_tags & own
        r["sldb"] += len(own_indexed)
        r["kimun"] += len(kim)
        r["matches"] += len(own_indexed & kim)
        for t in sorted(own_indexed - kim):
            r["differences"] += 1
            add("tag_missing_in_kimun", path, {"model": model, "tag": t})
        for t in sorted(kim - own_indexed):
            r["differences"] += 1
            if restates_model_tag(t, model_tags.get(model) or []):
                add("tag_dropped_by_model_validator", path, {"model": model, "tag": t})
            else:
                add("tag_only_in_kimun", path, {"model": model, "tag": t})
        derived = sldb_tags - own
        mt = set(model_tags.get(model) or [])
        dr = erow("tagged_as (derived)", model, "")
        dr["sldb"] += len(derived)
        from_model = derived & mt
        dr["differences"] += len(derived)
        model_derived[model] = model_derived.get(model, 0) + len(from_model)
        for t in sorted(derived - mt):
            add("tag_derived_unexplained", path, {"model": model, "tag": t})
    for model, n in sorted(model_derived.items()):
        if n:
            add("tag_from_model_semantics", model, {"model": model, "count": n})

    # has_section: the breadcrumbs of each section against kimun has-section
    for path, d in sorted(doc_by_path.items()):
        if not d.get("indexed"):
            continue
        model = d["model"]
        s_list = Counter((sldb.get("sections") or {}).get(d["export_id"], []))
        k_list = Counter(p["b"] for p in by_path.get(path, []) if p["rel"] == "has-section")
        r = erow("has_section", model, "")
        r["kimun_relation"] = "has-section"
        r["sldb"] += sum(s_list.values())
        r["kimun"] += sum(k_list.values())
        both = s_list & k_list
        r["matches"] += sum(both.values())
        only_s = sorted((s_list - both).elements())
        only_k = sorted((k_list - both).elements())
        if only_s or only_k:
            r["differences"] += len(only_s) + len(only_k)
            add("sections_differ", path, {"model": model, "only_sldb": only_s, "only_kimun": only_k})

    # relation types: the relation_type nodes against kimun `isa X RelationType`
    k_rt = {p["a"] for p in props if p["rel"] == "isa" and p["b"] == "RelationType"}
    s_rt = set(sldb.get("relation_types") or [])
    r = erow("relation_type node", "RelationTypeDoc", "")
    r["kimun_relation"] = "isa RelationType"
    r["sldb"], r["kimun"], r["matches"] = len(s_rt), len(k_rt), len(s_rt & k_rt)
    for t in sorted(s_rt - k_rt):
        r["differences"] += 1
        add("relation_type_missing_in_kimun", t, {"name": t})
    for t in sorted(k_rt - s_rt):
        r["differences"] += 1
        add("relation_type_only_in_kimun", t, {"name": t})

    other = []
    for o in sldb.get("other_edges") or []:
        if o["relation"] == "has_document":
            other.append({**o, "category": "compared", "explanation": "class membership: every document of each model, compared document by document in `classes`"})
            continue
        kind = "section_tagged_as" if (o["relation"] == "tagged_as" and o["source_kind"] == "section") else "model_level_edge"
        cat, why = EXPLANATIONS[kind]
        other.append({**o, "category": cat, "explanation": why})

    totals = Counter(d["category"] for d in differences)
    return {
        "classes": [classes[k] for k in sorted(classes)],
        "edges": [edges[k] for k in sorted(edges)],
        "differences": differences,
        "other_edges": other,
        "totals": {c: totals.get(c, 0) for c in CATEGORIES},
    }


def summarize_categories(differences: list[dict[str, Any]], group: str) -> dict[str, dict[str, int]]:
    """Counts of differences per `group` key (e.g. `model`) and category."""
    out: dict[str, Counter] = {}
    for d in differences:
        key = str(d.get(group) or "")
        out.setdefault(key, Counter())[d["category"]] += 1
    return {k: {c: v[c] for c in CATEGORIES if v[c]} for k, v in sorted(out.items())}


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


def _run(cmd: list[str], cwd: Path, env: dict[str, str] | None = None) -> subprocess.CompletedProcess:
    proc = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True, check=False, env=env)
    if proc.returncode != 0:
        raise RuntimeError(f"{' '.join(cmd[:4])} failed (exit {proc.returncode}): {proc.stderr.strip() or proc.stdout.strip()}")
    return proc


def prepare_synthetic(deskops_repo: Path, readers_dir: Path, tmp_dir: Path, sldb_python: Path) -> dict[str, Any]:
    """Generate the synthetic desk in `tmp_dir/desk` with the deskops package of `deskops_repo`'s
    HEAD (exported to `tmp_dir/code`), let sldb build its store and edge index there, and install
    the kimun readers under `kimun/`. Only the package leaves `deskops_repo`: no desk, no store."""
    import deskops_synthetic_desk as synth

    code = tmp_dir / "code"
    head = synth.export_deskops_code(deskops_repo, code)
    corpus = tmp_dir / "desk"
    manifest = synth.generate(corpus, code=code, work=tmp_dir / "work", python=sldb_python)
    env = dict(os.environ)
    env["PYTHONPATH"] = str(code)
    env["HOME"] = str(tmp_dir / "work" / "home")
    env["TMPDIR"] = str(tmp_dir)
    build = _run([str(sldb_python), "-m", "sldb", "stores", "build", "--store", ".sldb", "--format", "json"], corpus, env)
    rebuild = _run([str(sldb_python), "-m", "sldb", "edges", "rebuild", "--store", ".sldb", "--pythonpath", str(code)], corpus, env)
    build_diff = _run(["git", "status", "--short", "--", ".sldb"], corpus).stdout.splitlines()

    kimun_dir = corpus / "kimun"
    kimun_dir.mkdir()
    readers = sorted(readers_dir.glob("*.clj"))
    if not readers:
        raise FileNotFoundError(f"No .clj readers found in {readers_dir}")
    for clj in readers:
        shutil.copy2(clj, kimun_dir / clj.name)
    _run(["git", "add", "kimun"], corpus)
    _run(["git", "-c", "user.name=compare", "-c", "user.email=compare@local", "commit", "-qm", "kimun readers"], corpus)
    return {
        "deskops_code_head": head,
        "generator_commands": manifest["commands"],
        "edge_cases": manifest["edge_cases"],
        "sldb_build": json.loads(build.stdout) if build.stdout.strip().startswith("{") else build.stdout.strip(),
        "sldb_edges_rebuild": rebuild.stdout.strip(),
        "sldb_build_changed": build_diff,
        "copy": str(corpus),
        "code": str(code),
    }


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


def read_sldb_graph(copy_root: Path, sldb_python: Path, code: Path) -> dict[str, Any]:
    """Run `_SLDB_GRAPH_CODE` with `sldb_python` on the corpus: sldb's documents and edge index."""
    env = dict(os.environ)
    env["PYTHONPATH"] = str(code)
    proc = _run([str(sldb_python), "-c", _SLDB_GRAPH_CODE, str(copy_root)], copy_root, env)
    return json.loads(proc.stdout)


def sldb_task_records(sldb_graph: dict[str, Any]) -> list[dict[str, Any]]:
    """The TaskDoc family of `read_sldb_graph`, in the record shape of `extract_sldb_tasks`."""
    out = []
    for d in sldb_graph.get("documents") or []:
        if not str(d.get("model", "")).startswith("Task"):
            continue
        payload = d.get("payload") or {}
        out.append({
            "path": d["path"],
            "model": d["model"],
            "id": payload.get("id", d.get("name", "")),
            "depends_on": payload.get("depends_on") or [],
            "current_node": payload.get("current_node") or "",
        })
    return out


def load_explained(path: Path | None) -> dict[str, dict[str, Any]]:
    """The differences explained one by one after investigating them (`explained.json`)."""
    if path is None or not path.is_file():
        return {}
    data = json.loads(path.read_text(encoding="utf-8"))
    return {item["key"]: item for item in data}


def run_comparison(
    *,
    deskops_repo: Path = DEFAULT_DESKOPS_REPO,
    readers_dir: Path = DEFAULT_READERS_DIR,
    kimun_bin: Path = DEFAULT_KIMUN_BIN,
    pod_path: Path = DEFAULT_POD_PATH,
    memcap_bin: Path = DEFAULT_MEMCAP_BIN,
    lock_file: Path = DEFAULT_LOCK_FILE,
    sldb_python: Path = DEFAULT_SLDB_PYTHON,
    out_dir: Path | None = None,
    explained_file: Path | None = None,
    keep: bool = False,
) -> dict[str, Any]:
    """Generate the synthetic desk, read it with sldb and with kimun, and compare every class and edge."""
    tmp_dir = Path(tempfile.mkdtemp(prefix="kimun-deskops-cmp-", dir=os.environ.get("KIMUN_CMP_TMP") or "/dev/shm"))
    try:
        copy = prepare_synthetic(deskops_repo, readers_dir, tmp_dir, sldb_python)
        corpus = Path(copy["copy"])
        kimun_json = run_kimun_declare_read(corpus, kimun_bin, pod_path, memcap_bin, lock_file)
        sldb_graph = read_sldb_graph(corpus, sldb_python, Path(copy["code"]))
        props = kimun_propositions(kimun_json)
        result = compare_desk(sldb_graph, props, explained=load_explained(explained_file))
        tasks = compare_task_maps(
            extract_kimun_tasks(kimun_json),
            extract_sldb_tasks(sldb_task_records(sldb_graph)),
            scan_blank_frontmatter_paths(corpus),
            reading_errors=extract_kimun_reading_errors(kimun_json),
        )
        data = kimun_json.get("data") or {}
        result["run"] = {
            "corpus": "synthetic (scripts/deskops_synthetic_desk.py)",
            "deskops_code_head": copy["deskops_code_head"],
            "generator_commands": copy["generator_commands"],
            "edge_cases": copy["edge_cases"],
            "sldb_build_changed": copy["sldb_build_changed"],
            "sldb_edges_rebuild": copy["sldb_edges_rebuild"],
            "kimun_summary": data.get("summary") or {},
            "kimun_readings": data.get("readings") or [],
            "kimun_reading_errors": data.get("reading-errors") or [],
            "sldb_links": sldb_graph.get("links") or [],
            "sldb_problems": sldb_graph.get("problems") or [],
            "sldb_stale": sldb_graph.get("stale") or [],
            "sldb_unresolved": len(sldb_graph.get("unresolved") or []),
        }
        result["taskdoc_legacy"] = tasks["counts"]
        if out_dir is not None:
            out_dir.mkdir(parents=True, exist_ok=True)
            (out_dir / "result.json").write_text(json.dumps(result, indent=1, ensure_ascii=False, sort_keys=True) + "\n", encoding="utf-8")
        return result
    finally:
        if keep:
            print(f"synthetic desk kept at {tmp_dir}", file=sys.stderr)
        else:
            shutil.rmtree(tmp_dir)


def _parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Compare kimun's reading of a synthetic deskops desk against sldb's documents and edge index, class by class."
    )
    parser.add_argument("--deskops-repo", type=Path, default=DEFAULT_DESKOPS_REPO, help="where the deskops CODE is exported from (git archive HEAD deskops)")
    parser.add_argument("--readers-dir", type=Path, default=DEFAULT_READERS_DIR)
    parser.add_argument("--kimun-bin", type=Path, default=DEFAULT_KIMUN_BIN)
    parser.add_argument("--pod-path", type=Path, default=DEFAULT_POD_PATH)
    parser.add_argument("--memcap-bin", type=Path, default=DEFAULT_MEMCAP_BIN)
    parser.add_argument("--lock-file", type=Path, default=DEFAULT_LOCK_FILE)
    parser.add_argument("--sldb-python", type=Path, default=DEFAULT_SLDB_PYTHON)
    parser.add_argument("--out-dir", type=Path, default=None, help="write result.json here (default: nothing written)")
    parser.add_argument("--explained", type=Path, default=None, help="explained.json: differences explained one by one")
    parser.add_argument("--keep", action="store_true", help="keep the generated desk")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    """CLI entrypoint."""
    args = _parse_args(argv)
    explained = args.explained
    if explained is None and args.out_dir is not None and (args.out_dir / "explained.json").is_file():
        explained = args.out_dir / "explained.json"
    result = run_comparison(
        deskops_repo=args.deskops_repo,
        readers_dir=args.readers_dir,
        kimun_bin=args.kimun_bin,
        pod_path=args.pod_path,
        memcap_bin=args.memcap_bin,
        lock_file=args.lock_file,
        sldb_python=args.sldb_python,
        out_dir=args.out_dir,
        explained_file=explained,
        keep=args.keep,
    )
    print(json.dumps({"classes": result["classes"], "edges": result["edges"], "totals": result["totals"]}, indent=1, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
