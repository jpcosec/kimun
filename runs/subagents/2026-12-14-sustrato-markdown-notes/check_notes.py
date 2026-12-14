#!/usr/bin/env python3
"""02 and 04 carry the vigencia note with the retirement date and the current pointers."""
import sys

bad = []
checks = {
    "docs/v2/02-sustrato-computacional.md": ["Nota 2026-12-14", "2026-12-02", "00-nucleo.md"],
    "docs/v2/04-superficie-markdown.md": ["Nota 2026-12-14", "2026-12-02", "kimun.lib.markdown"],
}
for path, needles in checks.items():
    text = open(path).read()
    for n in needles:
        if n not in text:
            bad.append(f"{path}: falta {n}")
print("comprobados:", len(checks), "· fallos:", bad)
sys.exit(1 if bad else 0)
