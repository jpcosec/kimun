"""Live docs must not cite components/bases paths that do not exist.

The Polylith conversion moved every module under components/<name>/src/... and
bases/<name>/src/...; docs/v2 (excluding drafts/ and archive/) are the live
documents and should carry paths that exist in the repo.
"""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs" / "v2"
PATH_RE = re.compile(r"`((?:components|bases)/[^`]+)`")


def live_doc_paths():
    refs = []
    for doc in sorted(DOCS.rglob("*.md")):
        rel = doc.relative_to(ROOT).as_posix()
        if "/drafts/" in rel or "/archive/" in rel:
            continue
        text = doc.read_text(encoding="utf-8")
        for match in PATH_RE.finditer(text):
            token = match.group(1).split(":")[0]
            if any(ch in token for ch in "<>* "):
                continue
            refs.append((rel, token.rstrip(".,;")))
    return refs


class TestDocsPaths(unittest.TestCase):
    def test_live_docs_component_and_base_paths_exist(self):
        refs = live_doc_paths()
        self.assertGreater(len(refs), 0, "no components/bases paths found in live docs")
        missing = [f"{doc}: {token}" for doc, token in refs
                   if not (ROOT / token).exists()]
        self.assertEqual([], missing)

    def test_live_docs_do_not_cite_retired_src_kimun_paths(self):
        old = []
        for doc in sorted(DOCS.rglob("*.md")):
            rel = doc.relative_to(ROOT).as_posix()
            if "/drafts/" in rel or "/archive/" in rel or rel.endswith("19-polylith.md"):
                continue
            text = doc.read_text(encoding="utf-8")
            for match in re.finditer(r"(?<![\w/-])src/kimun/[A-Za-z0-9_./-]*", text):
                old.append(f"{rel}: {match.group(0)}")
        self.assertEqual([], old)


if __name__ == "__main__":
    unittest.main()
