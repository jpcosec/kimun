"""The wrapper's version follows the product's (resources/VERSION), in PEP 440 form.

`2.0.0-alpha.3` is `2.0.0a3`; pyproject.toml and kimun.__version__ must both say it, so a
release bump that forgets the wrapper fails here instead of shipping a stale wheel.
"""

from __future__ import annotations

import re
from pathlib import Path

import kimun

ROOT = Path(__file__).resolve().parents[2]


def pep440(version: str) -> str:
    m = re.fullmatch(r"(\d+\.\d+\.\d+)(?:-(alpha|beta|rc)\.(\d+))?", version.strip())
    assert m, f"unexpected product version {version!r}"
    base, pre, n = m.groups()
    return base + ({"alpha": "a", "beta": "b", "rc": "rc"}[pre] + n if pre else "")


def test_wrapper_version_follows_the_product():
    expected = pep440((ROOT / "resources" / "VERSION").read_text())
    pyproject = (ROOT / "python" / "pyproject.toml").read_text()
    declared = re.search(r'^version = "([^"]+)"', pyproject, re.M).group(1)
    assert declared == expected
    assert kimun.__version__ == expected
