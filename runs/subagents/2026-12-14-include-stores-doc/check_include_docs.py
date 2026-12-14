#!/usr/bin/env python3
"""Compares 06's include subcommands with face/cli/commands/include.cljc."""
import re
import sys

code = open("src/kimun/face/cli/commands/include.cljc").read()
block = re.search(r'\(def commands.*?\n  \{([^}]*)\}', code, re.S)
subs = set(re.findall(r'"([a-z]+)"', block.group(1))) if block else set()
doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("### include")
end = doc.find("### models", start)
section = doc[start:end]
bad = []
for sub in subs:
    row = [ln for ln in section.split("\n") if ln.startswith("| `include " + sub + "`")]
    if not row or "retirado" in row[0]:
        bad.append(sub)
for old in ("build", "status"):
    row = [ln for ln in section.split("\n") if ln.startswith("| `include " + old + "`")]
    if row and "retirado" not in row[0]:
        bad.append("falta marcar " + old)
print("vigentes en código:", sorted(subs))
print("fallos:", bad)
sys.exit(1 if bad else 0)
