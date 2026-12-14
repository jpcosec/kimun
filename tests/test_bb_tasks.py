"""`docs/v2/08-distribucion.md §3` lists exactly the tasks `bb.edn` declares, each with a description."""

import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def bb_tasks() -> set[str]:
    """Task names declared at the top level of `bb.edn` (two spaces of indent)."""
    text = (ROOT / "bb.edn").read_text(encoding="utf-8")
    return set(re.findall(r"^  ([a-z-]+) \{", text, re.M))


def doc_section() -> str:
    """The `§3 Tareas de bb.edn` section of `08-distribucion.md`."""
    text = (ROOT / "docs" / "v2" / "08-distribucion.md").read_text(encoding="utf-8")
    start = text.index("## 3. Tareas de `bb.edn`")
    end = text.index("## 4. Layout de release", start)
    return text[start:end]


def doc_rows() -> dict[str, str]:
    """`{task: what it does}` from the table rows of that section."""
    rows: dict[str, str] = {}
    for line in doc_section().splitlines():
        m = re.match(r"^\| `bb ([a-z-]+)(?: [^`]*)?` \| (.+) \|$", line)
        if m:
            rows[m.group(1)] = m.group(2)
    return rows


class TestBbTasksTable(unittest.TestCase):
    def test_the_document_lists_exactly_the_tasks_bb_edn_declares(self) -> None:
        self.assertEqual(sorted(bb_tasks()), sorted(doc_rows()),
                         "bb.edn and docs/v2/08-distribucion.md §3 disagree: add or drop the row")

    def test_every_row_says_what_the_task_does(self) -> None:
        for task, what in doc_rows().items():
            with self.subTest(task=task):
                self.assertGreater(len(what.strip()), 20, f"`bb {task}` has no description in 08 §3")


if __name__ == "__main__":
    unittest.main()
