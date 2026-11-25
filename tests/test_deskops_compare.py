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


if __name__ == "__main__":
    unittest.main()
