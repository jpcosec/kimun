"""Unit tests for scripts/deskops_compare.py."""

from __future__ import annotations

import json
from pathlib import Path
import sys
import tempfile
import unittest

REPO_ROOT = Path(__file__).resolve().parent.parent
if str(REPO_ROOT / "scripts") not in sys.path:
    sys.path.insert(0, str(REPO_ROOT / "scripts"))

import deskops_compare as dc


class TestNormalizeRef(unittest.TestCase):
    def test_strips_model_prefixes_and_sha256_suffix(self) -> None:
        self.assertEqual(dc.normalize_ref("RitualDoc:ritual-closeout"), "ritual-closeout")
        self.assertEqual(dc.normalize_ref("doc:TaskCodeDoc:task-x@sha256:abc"), "task-x")
        self.assertEqual(
            dc.normalize_ref("doc:TaskDocsDoc:task-y@sha256:0123456789abcdef"),
            "task-y",
        )
        self.assertEqual(dc.normalize_ref("doc:TaskDoc:task-y"), "task-y")
        self.assertEqual(dc.normalize_ref("task-z"), "task-z")

    def test_preserves_non_model_prefixes_and_handles_empty(self) -> None:
        self.assertEqual(dc.normalize_ref("host:robocop2"), "host:robocop2")
        self.assertEqual(dc.normalize_ref("system:deskops"), "system:deskops")
        self.assertEqual(dc.normalize_ref(""), "")
        self.assertEqual(dc.normalize_ref("   "), "")
        self.assertEqual(dc.normalize_ref(None), "")
        self.assertEqual(dc.normalize_ref("  doc:TaskDoc:task-trimmed  "), "task-trimmed")


class TestHasBlankLineInFrontmatter(unittest.TestCase):
    def test_detects_blank_line_inside_frontmatter(self) -> None:
        text = "---\nid: task-1\n\nstatus: draft\n---\n# Title\n"
        self.assertTrue(dc.has_blank_line_in_frontmatter(text))

    def test_detects_whitespace_only_line_and_crlf(self) -> None:
        text = "---\r\nid: task-1\r\n   \t\r\nstatus: draft\r\n---\r\nBody\r\n"
        self.assertTrue(dc.has_blank_line_in_frontmatter(text))

    def test_ignores_blank_lines_after_frontmatter_or_without_frontmatter(self) -> None:
        clean_fm = "---\nid: task-1\nstatus: draft\n---\n\n# Title\n\nBody\n"
        no_fm = "# Heading\n\n---\n\nText\n---\n"
        unclosed = "---\nid: task-1\n\nstatus: draft\n"
        empty_fm = "---\n---\n\n# Title\n"
        self.assertFalse(dc.has_blank_line_in_frontmatter(clean_fm))
        self.assertFalse(dc.has_blank_line_in_frontmatter(no_fm))
        self.assertFalse(dc.has_blank_line_in_frontmatter(unclosed))
        self.assertFalse(dc.has_blank_line_in_frontmatter(empty_fm))
        self.assertFalse(dc.has_blank_line_in_frontmatter(""))


class TestExtractKimunTasks(unittest.TestCase):
    def test_extracts_task_family_and_ignores_other_paths(self) -> None:
        envelope = {
            "ok": True,
            "command": "declare read",
            "data": {
                "read-propositions": [
                    {
                        "r": "desk.base/isa",
                        "a": {"term": "task-alpha"},
                        "b": {"term": "Task"},
                        "context": "desk.tasks",
                        "source": {"path": "desk/tasks/task-alpha.md"},
                        "sources": [{"path": "desk/tasks/task-alpha.md"}],
                    },
                    {
                        "r": "desk.base/depends-on",
                        "a": {"term": "task-alpha"},
                        "b": {"term": "doc:TaskCodeDoc:task-zeta@sha256:deadbeef"},
                        "context": "desk.tasks",
                        "source": {"path": "desk/tasks/task-alpha.md"},
                        "sources": [{"path": "desk/tasks/task-alpha.md"}],
                    },
                    {
                        "r": "desk.base/depends-on",
                        "a": {"term": "task-alpha"},
                        "b": {"term": "task-beta"},
                        "context": "desk.tasks",
                        "source": {"path": "desk/tasks/task-alpha.md"},
                        "sources": [{"path": "desk/tasks/task-alpha.md"}],
                    },
                    {
                        "r": "desk.base/at-node",
                        "a": {"term": "task-alpha"},
                        "b": {"term": "RitualDoc:ritual-execution"},
                        "context": "desk.tasks",
                        "source": {"path": "desk/tasks/task-alpha.md"},
                        "sources": [{"path": "desk/tasks/task-alpha.md"}],
                    },
                    {
                        "r": "desk.base/isa",
                        "a": {"term": "task-nested"},
                        "b": {"term": "Task"},
                        "context": "desk.tasks",
                        "source": {"path": "./desk/tasks/phase1/task-nested.md"},
                    },
                    # Non-TaskDoc paths should be excluded
                    {
                        "r": "desk.base/isa",
                        "a": {"term": "board-001"},
                        "b": {"term": "Board"},
                        "context": "desk.board",
                        "source": {"path": "desk/tasks/Board.md"},
                    },
                    {
                        "r": "desk.base/isa",
                        "a": {"term": "task-drawer-1"},
                        "b": {"term": "DrawerTask"},
                        "context": "desk.drawer-tasks",
                        "source": {"path": "desk/drawer/tasks/task-drawer-1.md"},
                    },
                ],
                "reading-errors": [
                    {
                        "path": "desk/tasks/task-broken.md",
                        "pattern": "desk/tasks/**/task-*.md",
                        "type": "declare/reading",
                        "message": "NullPointerException",
                    },
                    {
                        "path": "desk/reviews/r1.md",
                        "pattern": "desk/reviews/**/*.md",
                        "type": "declare/reading",
                        "message": "ignored",
                    },
                ],
            },
        }

        tasks = dc.extract_kimun_tasks(envelope)
        self.assertEqual(
            tasks,
            {
                "desk/tasks/phase1/task-nested.md": {
                    "id": "task-nested",
                    "depends_on": [],
                    "current_node": "",
                },
                "desk/tasks/task-alpha.md": {
                    "id": "task-alpha",
                    "depends_on": ["task-beta", "task-zeta"],
                    "current_node": "ritual-execution",
                },
            },
        )
        errors = dc.extract_kimun_reading_errors(envelope)
        self.assertEqual(list(errors.keys()), ["desk/tasks/task-broken.md"])
        self.assertEqual(errors["desk/tasks/task-broken.md"][0]["type"], "declare/reading")

    def test_failed_envelope_raises(self) -> None:
        with self.assertRaises(ValueError):
            dc.extract_kimun_tasks({"ok": False, "error": {"type": "declare/eval", "message": "boom"}})

    def test_accepts_unwrapped_data_and_shared_sources(self) -> None:
        raw_data = {
            "read-propositions": [
                {
                    "r": "desk.base/isa",
                    "a": {"term": "task-shared"},
                    "b": {"term": "Task"},
                    "sources": [
                        {"path": "desk/tasks/task-one.md"},
                        {"path": "desk/tasks/task-two.md"},
                    ],
                },
                {
                    "r": "desk.base/depends-on",
                    "a": {"term": "task-shared"},
                    "b": {"term": "doc:TaskDoc:task-base"},
                    "sources": [
                        {"path": "desk/tasks/task-one.md"},
                        {"path": "desk/tasks/task-two.md"},
                    ],
                },
            ]
        }
        tasks = dc.extract_kimun_tasks(raw_data)
        self.assertEqual(set(tasks.keys()), {"desk/tasks/task-one.md", "desk/tasks/task-two.md"})
        self.assertEqual(tasks["desk/tasks/task-one.md"]["depends_on"], ["task-base"])
        self.assertEqual(tasks["desk/tasks/task-two.md"]["depends_on"], ["task-base"])


class TestScanBlankFrontmatterPaths(unittest.TestCase):
    def test_scans_only_task_doc_family_files(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "desk" / "tasks" / "nested").mkdir(parents=True)
            (root / "desk" / "drawer" / "tasks").mkdir(parents=True)
            (root / "desk" / "tasks" / "task-clean.md").write_text(
                "---\nid: task-clean\nstatus: draft\n---\n# Clean\n", encoding="utf-8"
            )
            (root / "desk" / "tasks" / "nested" / "task-blank.md").write_text(
                "---\nid: task-blank\n\nstatus: draft\n---\n# Blank\n", encoding="utf-8"
            )
            (root / "desk" / "tasks" / "Board.md").write_text(
                "---\nid: board-001\n\ntasks: []\n---\n", encoding="utf-8"
            )
            (root / "desk" / "drawer" / "tasks" / "task-drawer.md").write_text(
                "---\nid: task-drawer\n\nstatus: deferred\n---\n", encoding="utf-8"
            )
            self.assertEqual(
                dc.scan_blank_frontmatter_paths(root),
                ["desk/tasks/nested/task-blank.md"],
            )


class TestExtractSldbTasks(unittest.TestCase):
    def test_normalizes_list_and_edge_nodes(self) -> None:
        records = [
            {
                "path": "desk/tasks/task-a.md",
                "model": "TaskCodeDoc",
                "id": "doc:TaskCodeDoc:task-a",
                "depends_on": ["doc:TaskDoc:task-b@sha256:1234", "task-c", "task-c"],
                "current_node": "RitualDoc:ritual-closeout",
            },
            {
                "path": "desk/tasks/Board.md",
                "model": "BoardDoc",
                "id": "board-001",
            },
        ]
        extracted = dc.extract_sldb_tasks(records)
        self.assertEqual(
            extracted,
            {
                "desk/tasks/task-a.md": {
                    "id": "task-a",
                    "depends_on": ["task-b", "task-c"],
                    "current_node": "ritual-closeout",
                    "model": "TaskCodeDoc",
                }
            },
        )

        edge_payload = {
            "nodes": [
                {
                    "node_type": "TaskDocsDoc",
                    "semantics": {"path": "desk/tasks/task-d.md", "model": "TaskDocsDoc"},
                    "payload": {
                        "id": "task-d",
                        "depends_on": [],
                        "current_node": "ritual-execution",
                    },
                },
                {"node_type": "sldb_store", "semantics": {}, "facets": {}},
            ]
        }
        self.assertEqual(
            dc.extract_sldb_tasks(edge_payload),
            {
                "desk/tasks/task-d.md": {
                    "id": "task-d",
                    "depends_on": [],
                    "current_node": "ritual-execution",
                    "model": "TaskDocsDoc",
                }
            },
        )


class TestCompareTaskMaps(unittest.TestCase):
    def test_exact_match(self) -> None:
        kimun = {
            "desk/tasks/task-1.md": {
                "id": "task-1",
                "depends_on": ["task-0"],
                "current_node": "ritual-execution",
            }
        }
        sldb = {
            "desk/tasks/task-1.md": {
                "id": "doc:TaskCodeDoc:task-1",
                "depends_on": ["doc:TaskCodeDoc:task-0@sha256:abcdef"],
                "current_node": "RitualDoc:ritual-execution",
                "model": "TaskCodeDoc",
            }
        }
        res = dc.compare_task_maps(kimun, sldb, [])
        self.assertEqual(res["counts"]["exact_matches"], 1)
        self.assertEqual(res["counts"]["total_discrepancies"], 0)
        self.assertEqual(res["counts"]["sldb_by_model"], {"TaskCodeDoc": 1})

    def test_missing_tasks_and_blank_frontmatter_categorization(self) -> None:
        kimun = {
            "desk/tasks/task-only-kimun.md": {
                "id": "task-only-kimun",
                "depends_on": [],
                "current_node": "ritual-execution",
            }
        }
        sldb = {
            "desk/tasks/task-blank-fm.md": {
                "id": "task-blank-fm",
                "depends_on": ["task-dep"],
                "current_node": "ritual-execution",
                "model": "TaskCodeDoc",
            },
            "desk/tasks/task-errored.md": {
                "id": "task-errored",
                "depends_on": [],
                "current_node": "ritual-execution",
                "model": "TaskDocsDoc",
            },
        }
        errors = {
            "desk/tasks/task-errored.md": [
                {"path": "desk/tasks/task-errored.md", "type": "declare/reading", "message": "err"}
            ]
        }
        res = dc.compare_task_maps(
            kimun,
            sldb,
            blank_fm_paths=["desk/tasks/task-blank-fm.md"],
            reading_errors=errors,
        )
        c = res["counts"]
        d = res["diff"]
        self.assertEqual(c["missing_in_kimun"], 2)
        self.assertEqual(c["missing_in_kimun_blank_frontmatter"], 1)
        self.assertEqual(c["missing_in_kimun_other"], 1)
        self.assertEqual(c["missing_in_sldb"], 1)
        self.assertEqual(c["missing_in_sldb_other"], 1)
        self.assertEqual(c["total_discrepancies_blank_frontmatter"], 1)
        self.assertEqual(c["total_discrepancies_other"], 2)
        self.assertEqual(c["kimun_reading_errors"], 1)
        self.assertEqual(d["missing_in_kimun"]["blank_frontmatter"][0]["path"], "desk/tasks/task-blank-fm.md")
        self.assertEqual(d["missing_in_kimun"]["other"][0]["path"], "desk/tasks/task-errored.md")
        self.assertIn("reading_errors", d["missing_in_kimun"]["other"][0])
        self.assertEqual(d["missing_in_sldb"]["other"][0]["path"], "desk/tasks/task-only-kimun.md")

    def test_field_mismatches_id_depends_on_current_node_and_blank_fm(self) -> None:
        kimun = {
            "desk/tasks/task-deps.md": {
                "id": "task-deps",
                "depends_on": ["task-a", "task-b"],
                "current_node": "ritual-execution",
            },
            "desk/tasks/task-node.md": {
                "id": "task-node-wrong",
                "depends_on": [],
                "current_node": "ritual-execution",
            },
            "desk/tasks/task-blank-partial.md": {
                "id": "task-blank-partial",
                "depends_on": [],
                "current_node": "",
            },
        }
        sldb = {
            "desk/tasks/task-deps.md": {
                "id": "task-deps",
                "depends_on": ["task-b", "task-c"],
                "current_node": "ritual-execution",
                "model": "TaskCodeDoc",
            },
            "desk/tasks/task-node.md": {
                "id": "task-node",
                "depends_on": [],
                "current_node": "ritual-closeout",
                "model": "TaskDecisionDoc",
            },
            "desk/tasks/task-blank-partial.md": {
                "id": "task-blank-partial",
                "depends_on": ["task-x"],
                "current_node": "ritual-execution",
                "model": "TaskDebugDoc",
            },
        }
        res = dc.compare_task_maps(kimun, sldb, ["desk/tasks/task-blank-partial.md"])
        c = res["counts"]
        d = res["diff"]

        self.assertEqual(c["field_mismatches"], 3)
        self.assertEqual(c["field_mismatches_blank_frontmatter"], 1)
        self.assertEqual(c["field_mismatches_other"], 2)
        self.assertEqual(
            c["field_mismatch_by_field"],
            {"id": 1, "depends_on": 2, "current_node": 2},
        )

        other_by_path = {item["path"]: item for item in d["field_mismatches"]["other"]}
        self.assertEqual(
            other_by_path["desk/tasks/task-deps.md"]["differences"]["depends_on"],
            {
                "kimun": ["task-a", "task-b"],
                "sldb": ["task-b", "task-c"],
                "only_in_kimun": ["task-a"],
                "only_in_sldb": ["task-c"],
            },
        )
        self.assertEqual(
            set(other_by_path["desk/tasks/task-node.md"]["mismatched_fields"]),
            {"id", "current_node"},
        )
        self.assertEqual(
            d["field_mismatches"]["blank_frontmatter"][0]["path"],
            "desk/tasks/task-blank-partial.md",
        )
        # Ensure JSON round-trip works cleanly
        json.dumps(res)

    def test_compare_is_deterministic_across_input_order(self) -> None:
        k1 = {
            "desk/tasks/task-b.md": {"id": "task-b", "depends_on": ["task-z", "task-a"], "current_node": "ritual-execution"},
            "desk/tasks/task-a.md": {"id": "task-a", "depends_on": [], "current_node": "ritual-execution"},
        }
        k2 = {
            "desk/tasks/task-a.md": {"id": "task-a", "depends_on": [], "current_node": "ritual-execution"},
            "desk/tasks/task-b.md": {"id": "task-b", "depends_on": ["task-a", "task-z"], "current_node": "ritual-execution"},
        }
        s1 = {
            "desk/tasks/task-b.md": {"id": "task-b", "depends_on": ["task-a"], "current_node": "ritual-closeout", "model": "TaskCodeDoc"},
            "desk/tasks/task-c.md": {"id": "task-c", "depends_on": [], "current_node": "ritual-execution", "model": "TaskDocsDoc"},
            "desk/tasks/task-a.md": {"id": "task-a", "depends_on": [], "current_node": "ritual-execution", "model": "TaskCodeDoc"},
        }
        s2 = dict(reversed(list(s1.items())))
        res1 = dc.compare_task_maps(k1, s1, ["desk/tasks/task-c.md"])
        res2 = dc.compare_task_maps(k2, s2, ["desk/tasks/task-c.md"])
        self.assertEqual(json.dumps(res1, sort_keys=True), json.dumps(res2, sort_keys=True))


def _prop(rel: str, a: str, b: object, path: str) -> dict:
    return {"rel": rel, "a": a, "b": b, "context": "", "paths": [path]}


class TestKimunPropositions(unittest.TestCase):
    def test_terms_and_literals_and_short_relation_names(self) -> None:
        read = {"ok": True, "data": {"read-propositions": [
            {"r": "desk.base/isa", "a": {"term": "t1"}, "b": {"term": "Task"}, "context": "desk.tasks",
             "sources": [{"path": "./desk/tasks/task-1.md"}]},
            {"r": "desk.base/has-section", "a": {"term": "t1"}, "b": "Task 1 > Goal", "context": "desk.sections",
             "source": {"path": "desk/tasks/task-1.md"}},
        ]}}
        props = dc.kimun_propositions(read)
        self.assertEqual(props[0], {"rel": "isa", "a": "t1", "b": "Task", "context": "desk.tasks", "paths": ["desk/tasks/task-1.md"]})
        self.assertEqual(props[1]["b"], "Task 1 > Goal")

    def test_canonical_ref_reduces_markdown_paths(self) -> None:
        self.assertEqual(dc.canonical_ref("desk/tasks/task-x.md"), "task-x")
        self.assertEqual(dc.canonical_ref("doc:TaskCodeDoc:task-x@sha256:ab12"), "task-x")
        self.assertEqual(dc.canonical_ref("https://example.org/a"), "https://example.org/a")


class TestCompareDesk(unittest.TestCase):
    def _sldb(self) -> dict:
        return {
            "documents": [
                {"export_id": "TaskCodeDoc:task-1", "model": "TaskCodeDoc", "name": "task-1", "path": "desk/tasks/task-1.md",
                 "indexed": True, "payload": {"id": "task-1", "depends_on": ["task-0"], "current_node": "ritual-execution",
                                              "tags": ["topic:x"], "references": ["desk/plans/p.md"]}},
                {"export_id": "TaskCodeDoc:task-0", "model": "TaskCodeDoc", "name": "task-0", "path": "desk/tasks/task-0.md",
                 "indexed": True, "payload": {"id": "task-0"}},
                {"export_id": "RitualDoc:ritual-execution", "model": "RitualDoc", "name": "ritual-execution",
                 "path": "desk/rituals/execution.md", "indexed": True, "payload": {"id": "ritual-execution"}},
                {"export_id": "RunDoc:run-1", "model": "RunDoc", "name": "run-1", "path": "runs/subagents/r1/run.md",
                 "indexed": True, "payload": {"id": "run-1", "task_id": "task-1"}},
                {"export_id": "ReviewDoc:rev-1", "model": "ReviewDoc", "name": "rev-1", "path": "desk/reviews/t/p-1.md",
                 "indexed": True, "payload": {"id": "rev-1", "subject": "doc:TaskCodeDoc:task-9@sha256:aa"}},
            ],
            "doc_edges": [
                {"relation": "references", "field": "depends_on", "origin": "schema", "source": "TaskCodeDoc:task-1",
                 "source_model": "TaskCodeDoc", "source_name": "task-1", "source_path": "desk/tasks/task-1.md",
                 "target": "TaskCodeDoc:task-0", "target_model": "TaskCodeDoc", "target_name": "task-0", "target_path": "desk/tasks/task-0.md"},
                {"relation": "references", "field": "current_node", "origin": "schema", "source": "TaskCodeDoc:task-1",
                 "source_model": "TaskCodeDoc", "source_name": "task-1", "source_path": "desk/tasks/task-1.md",
                 "target": "RitualDoc:ritual-execution", "target_model": "RitualDoc", "target_name": "ritual-execution",
                 "target_path": "desk/rituals/execution.md"},
                {"relation": "task_activates", "field": "", "origin": "relation_doc", "relation_doc": "execution-task_activates",
                 "source": "RitualDoc:ritual-execution", "source_model": "RitualDoc", "source_name": "ritual-execution",
                 "source_path": "desk/rituals/execution.md", "target": "RitualDoc:ritual-testing", "target_model": "RitualDoc",
                 "target_name": "ritual-testing", "target_path": ""},
            ],
            "tagged": {"TaskCodeDoc:task-1": ["topic:x", "type.workflow.task"]},
            "sections": {"TaskCodeDoc:task-1": ["Task 1", "Task 1 > Goal"]},
            "relation_types": ["task_activates"],
            "unresolved": [{"source": "ReviewDoc:rev-1", "model": "ReviewDoc", "field": "subject",
                            "target": "doc:TaskCodeDoc:task-9@sha256:aa", "reason": "missing_document",
                            "source_path": "desk/reviews/t/p-1.md"}],
            "other_edges": [{"relation": "has_field", "source_kind": "model", "target_kind": "field", "count": 3}],
            "model_tags": {"TaskCodeDoc": ["type.workflow.task"]},
            "task_type_models": {"task.code": "TaskCodeDoc"},
            "reference_models": {"TaskCodeDoc": {"depends_on": ["TaskDoc"]}},
            "ref_fields": {"TaskCodeDoc": ["current_node", "depends_on", "references"], "RunDoc": ["task_id"]},
            "includes": [{"model": "TaskDoc", "glob": "desk/tasks/task-*.md"}, {"model": "RunDoc", "path": "runs/subagents/r1/run.md"}],
        }

    def _props(self) -> list:
        t1 = "desk/tasks/task-1.md"
        return [
            _prop("isa", "task-1", "Task", t1), _prop("has-type", "task-1", "task.code", t1),
            _prop("depends-on", "task-1", "task-0", t1), _prop("at-node", "task-1", "ritual-execution", t1),
            _prop("cites", "task-1", "desk/plans/p.md", t1), _prop("tagged", "task-1", "topic:x", t1),
            _prop("has-section", "task-1", "Task 1", t1), _prop("has-section", "task-1", "Task 1 > Goal", t1),
            _prop("isa", "task-0", "Task", "desk/tasks/task-0.md"), _prop("has-type", "task-0", "task.code", "desk/tasks/task-0.md"),
            _prop("isa", "ritual-execution", "Ritual", "desk/rituals/execution.md"),
            _prop("task-activates", "ritual-execution", "ritual-testing", "desk/lifecycle/execution-task_activates.md"),
            _prop("isa", "task_activates", "RelationType", "desk/lifecycle/type-task_activates.md"),
            _prop("isa", "run-1", "Run", "runs/subagents/r1/run.md"), _prop("run-of-task", "run-1", "task-1", "runs/subagents/r1/run.md"),
            _prop("isa", "rev-1", "Review", "desk/reviews/t/p-1.md"), _prop("has-subject", "rev-1", "task-9", "desk/reviews/t/p-1.md"),
            _prop("isa", "run-2", "Run", "runs/subagents/r2/run.md"),
        ]

    def test_every_difference_is_classified(self) -> None:
        res = dc.compare_desk(self._sldb(), self._props())
        kinds = {(d["kind"], d["category"]) for d in res["differences"]}
        self.assertIn(("edge_target_unresolved", "sldb artifact"), kinds)
        self.assertIn(("edge_bare_id_not_indexed", "sldb artifact"), kinds)
        self.assertIn(("edge_target_not_a_document", "sldb artifact"), kinds)
        self.assertIn(("kimun_doc_untracked_in_sldb", "sldb artifact"), kinds)
        self.assertIn(("tag_from_model_semantics", "out of profile"), kinds)
        self.assertEqual(res["totals"]["unexplained"], 0, res["differences"])
        self.assertEqual(res["other_edges"][0]["category"], "out of profile")

    def test_classes_count_both_sides(self) -> None:
        res = dc.compare_desk(self._sldb(), self._props())
        rows = {r["model"]: r for r in res["classes"]}
        self.assertEqual(rows["TaskCodeDoc"], {"model": "TaskCodeDoc", "kimun_class": "Task", "sldb": 2, "kimun": 2, "matches": 2, "differences": 0})
        self.assertEqual(rows["RunDoc"]["sldb"], 1)
        self.assertEqual(rows["RunDoc"]["kimun"], 2)
        edges = {(e["relation"], e["source_model"], e["field"]): e for e in res["edges"]}
        self.assertEqual(edges[("task_activates", "RitualDoc", "")]["matches"], 1)
        self.assertEqual(edges[("has_section", "TaskCodeDoc", "")]["matches"], 2)
        self.assertEqual(edges[("references", "TaskCodeDoc", "depends_on")]["matches"], 1)

    def test_a_missing_edge_or_class_is_unexplained(self) -> None:
        props = [p for p in self._props() if p["rel"] not in ("depends-on", "task-activates") and p["b"] != "Ritual"]
        res = dc.compare_desk(self._sldb(), props)
        unexplained = sorted(d["kind"] for d in res["differences"] if d["category"] == "unexplained")
        self.assertEqual(unexplained, ["doc_missing_in_kimun", "edge_missing_in_kimun", "edge_missing_in_kimun", "field_values_differ"])

    def test_explained_entries_override_the_category(self) -> None:
        props = [p for p in self._props() if p["rel"] != "depends-on"]
        first = dc.compare_desk(self._sldb(), props)
        key = next(d["key"] for d in first["differences"] if d["kind"] == "field_values_differ")
        res = dc.compare_desk(self._sldb(), props, explained={key: {"category": "reader gap", "explanation": "x"}})
        item = next(d for d in res["differences"] if d["key"] == key)
        self.assertEqual((item["category"], item["explanation"]), ("reader gap", "x"))

    def test_a_path_reduced_to_a_file_stem_that_is_not_the_id_is_a_reader_gap(self) -> None:
        sldb = self._sldb()
        sldb["documents"].append({"export_id": "BoardDoc:board-001", "model": "BoardDoc", "name": "board-001",
                                  "path": "desk/tasks/Board.md", "indexed": True,
                                  "payload": {"id": "board-001", "rituals": ["desk/rituals/execution.md"]}})
        sldb["doc_edges"].append({"relation": "contains", "field": "rituals", "origin": "containment",
                                  "source": "BoardDoc:board-001", "source_model": "BoardDoc", "source_name": "board-001",
                                  "source_path": "desk/tasks/Board.md", "target": "RitualDoc:ritual-execution",
                                  "target_model": "RitualDoc", "target_name": "ritual-execution",
                                  "target_path": "desk/rituals/execution.md"})
        sldb["ref_fields"]["BoardDoc"] = ["rituals"]
        board = "desk/tasks/Board.md"
        props = self._props() + [_prop("isa", "board-001", "Board", board), _prop("has-rituals", "board-001", "execution", board)]
        res = dc.compare_desk(sldb, props)
        gaps = [d for d in res["differences"] if d["kind"] == "edge_target_by_file_stem"]
        self.assertEqual([(d["kimun"], d["sldb"], d["category"]) for d in gaps], [("execution", "ritual-execution", "reader gap")])
        self.assertEqual(res["totals"]["unexplained"], 0, res["differences"])

    def test_restates_model_tag(self) -> None:
        self.assertTrue(dc.restates_model_tag("workspace:desk", ["workspace.desk.runs"]))
        self.assertFalse(dc.restates_model_tag("system:deskops", ["workspace.desk.runs"]))
        self.assertFalse(dc.restates_model_tag("plain", ["plain"]))


# --- the comparison itself, on the synthetic desk -------------------------------------------

_NEEDS = (dc.DEFAULT_SLDB_PYTHON, dc.DEFAULT_KIMUN_BIN, dc.DEFAULT_POD_PATH, dc.DEFAULT_MEMCAP_BIN, dc.DEFAULT_DESKOPS_REPO / ".git")

# every class the generator writes: (sldb documents, kimun documents, matches). kimun reads one
# file more than sldb tracks where a file is outside store.yaml's lists (see UNTRACKED).
EXPECTED_CLASSES = {
    "AtomAdrDoc": (3, 3, 3), "AtomDoc": (2, 2, 2), "BoardDoc": (1, 1, 1), "CrossroadDoc": (2, 2, 2),
    "InboxNoteDoc": (2, 2, 2), "MaterializationContractDoc": (1, 1, 1), "PillDoc": (1, 2, 1),
    "RelationDoc": (15, 15, 15), "RelationTypeDoc": (23, 23, 23), "RepositoryDoc": (1, 1, 1),
    "ReviewDoc": (2, 2, 2), "RitualDoc": (4, 4, 4), "RoleDoc": (1, 1, 1), "RuleDoc": (19, 19, 19),
    "RunDoc": (2, 3, 2), "RuntimeProfileDoc": (1, 2, 1), "TaskAggregateDoc": (1, 1, 1),
    "TaskCodeDoc": (3, 3, 3), "TaskDebugDoc": (1, 1, 1), "TaskDecisionDoc": (1, 1, 1),
    "TaskDocsDoc": (1, 1, 1), "TaskExternalDoc": (1, 1, 1), "TaskRefactorDoc": (1, 1, 1),
    "ViewDoc": (5, 5, 5),
}

UNTRACKED = {
    "desk/contexts/pills.md",  # written by `deskops init`, not tracked by it
    "desk/runtimes/runtime-pi-deepseek-flash.md",  # written by `deskops init`, not tracked by it
    "runs/subagents/run-synth-untracked/run.md",  # rendered with `sldb render`, never tracked
}

# (relation, source model, field) -> (sldb, kimun, matches, differences)
EXPECTED_EDGES = {
    ("contains", "BoardDoc", "rituals"): (4, 4, 0, 4),
    ("contains", "BoardDoc", "pills"): (0, 1, 0, 1),
    ("field", "BoardDoc", "pills"): (1, 1, 1, 0),
    ("field", "BoardDoc", "rituals"): (4, 4, 4, 0),
    ("field", "BoardDoc", "tasks"): (0, 0, 0, 0),
    ("references", "TaskCodeDoc", "depends_on"): (2, 3, 2, 1),
    ("references", "TaskCodeDoc", "current_node"): (3, 3, 3, 0),
    ("references", "TaskCodeDoc", "atoms"): (1, 1, 1, 0),
    ("references", "TaskCodeDoc", "references"): (1, 3, 1, 2),
    ("references", "AtomAdrDoc", "supersedes"): (1, 1, 1, 0),
    ("references", "AtomAdrDoc", "partial_supersedes"): (1, 1, 1, 0),
    ("references", "ReviewDoc", "subject"): (2, 2, 2, 0),
    ("references", "RunDoc", "task_id"): (0, 2, 0, 2),
    ("references", "RunDoc", "role_id"): (0, 2, 0, 2),
    ("supersedes", "AtomAdrDoc", ""): (2, 2, 2, 0),
    ("task_completes", "RitualDoc", ""): (1, 1, 1, 0),
    ("task_hands_to_closeout", "RitualDoc", ""): (1, 1, 1, 0),
    ("task_hands_to_testing", "RitualDoc", ""): (1, 1, 1, 0),
    ("task_returns_to_execution", "RitualDoc", ""): (1, 1, 1, 0),
    ("superseded", "RitualDoc", ""): (3, 3, 3, 0),
    ("resolved-by", "RitualDoc", ""): (3, 3, 3, 0),
    ("legacy-resolved", "RitualDoc", ""): (3, 3, 3, 0),
    ("relation_type node", "RelationTypeDoc", ""): (23, 23, 23, 0),
    ("tagged_as", "ReviewDoc", "tags"): (1, 2, 1, 1),
    ("tagged_as", "TaskCodeDoc", "tags"): (1, 1, 1, 0),
    ("tagged_as", "AtomAdrDoc", "tags"): (3, 3, 3, 0),
    ("tagged_as", "RunDoc", "tags"): (1, 1, 1, 0),
    ("has_section", "ReviewDoc", ""): (6, 6, 6, 0),
    ("has_section", "TaskCodeDoc", ""): (21, 21, 21, 0),
    ("has_section", "ViewDoc", ""): (10, 10, 10, 0),
}

# every difference the synthetic desk produces, by kind: each one has a category other than
# unexplained, and any other difference fails the test
EXPECTED_DIFFERENCES = {
    ("tag_from_model_semantics", "out of profile"): 22,
    ("tag_dropped_by_model_validator", "out of profile"): 1,
    ("kimun_doc_untracked_in_sldb", "sldb artifact"): 3,
    ("edge_target_unresolved", "sldb artifact"): 3,
    ("edge_target_not_a_document", "sldb artifact"): 3,
    ("edge_bare_id_not_indexed", "sldb artifact"): 2,
    ("edge_target_by_file_stem", "reader gap"): 4,
}


@unittest.skipUnless(all(p.exists() for p in _NEEDS), "needs the sldb venv, bin/kimun, the treesitter pod, memcap and the deskops code")
class TestSyntheticDeskComparison(unittest.TestCase):
    """`run_comparison` on the desk `deskops_synthetic_desk` writes: per class, per edge, per difference."""

    result: dict

    @classmethod
    def setUpClass(cls) -> None:
        cls.result = dc.run_comparison()

    def test_the_corpus_is_synthetic(self) -> None:
        run = self.result["run"]
        self.assertEqual(run["corpus"], "synthetic (scripts/deskops_synthetic_desk.py)")
        self.assertEqual(run["sldb_links"], [], "the generated store must not link the deskops owner store")
        self.assertEqual(run["kimun_reading_errors"], [])
        self.assertEqual(run["sldb_problems"], [])

    def test_per_class(self) -> None:
        rows = {r["model"]: (r["sldb"], r["kimun"], r["matches"]) for r in self.result["classes"]}
        self.assertEqual(rows, EXPECTED_CLASSES)

    def test_per_edge(self) -> None:
        rows = {(e["relation"], e["source_model"], e["field"]): (e["sldb"], e["kimun"], e["matches"], e["differences"])
                for e in self.result["edges"]}
        for key, want in EXPECTED_EDGES.items():
            self.assertEqual(rows.get(key), want, key)
        sections = [v for k, v in rows.items() if k[0] == "has_section"]
        self.assertEqual(len(sections), len(EXPECTED_CLASSES) - 2)  # RelationDoc and RelationTypeDoc have none
        self.assertTrue(all(s == m and d == 0 for s, _, m, d in sections))
        fields = [v for k, v in rows.items() if k[0] == "field"]
        self.assertTrue(fields and all(d == 0 for *_, d in fields), "every reference field holds the same values")

    def test_every_difference_is_explained(self) -> None:
        from collections import Counter

        diffs = self.result["differences"]
        self.assertEqual([d for d in diffs if d["category"] == "unexplained"], [])
        self.assertEqual(dict(Counter((d["kind"], d["category"]) for d in diffs)), EXPECTED_DIFFERENCES)
        self.assertEqual(self.result["totals"], {"reader gap": 4, "sldb artifact": 11, "out of profile": 23,
                                                 "real kimun bug": 0, "unexplained": 0})

    def test_the_edge_cases_show_up(self) -> None:
        by_kind: dict[str, set[str]] = {}
        for d in self.result["differences"]:
            by_kind.setdefault(d["kind"], set()).add(d["path"])
        self.assertEqual(by_kind["kimun_doc_untracked_in_sldb"], UNTRACKED)
        self.assertIn("desk/tasks/task-delta-missing-dep.md", by_kind["edge_target_unresolved"])
        self.assertIn("desk/tasks/task-gamma-uses-all.md", by_kind["edge_target_unresolved"])
        self.assertEqual(by_kind["tag_dropped_by_model_validator"], {"desk/reviews/task-synth-docs/preflight-1.md"})
        self.assertEqual(by_kind["edge_target_by_file_stem"], {"desk/tasks/Board.md"})
        # the review whose frontmatter has a blank line is read by both sides with all its fields
        self.assertNotIn("desk/reviews/task-alpha-base/owner-1.md", {d["path"] for d in self.result["differences"]})
        self.assertEqual(self.result["taskdoc_legacy"]["total_discrepancies"], 0)
        self.assertEqual(self.result["taskdoc_legacy"]["exact_matches"], 9)


if __name__ == "__main__":
    unittest.main()
