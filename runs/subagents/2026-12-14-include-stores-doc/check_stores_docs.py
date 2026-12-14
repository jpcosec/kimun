#!/usr/bin/env python3
"""Checks the stores note against face/cli/commands/stores.cljc (current subcommands)."""
import re
import sys

code = open("src/kimun/face/cli/commands/stores.cljc").read()
# the dispatch map names current subcommands near the end
block = re.search(r'\(def commands.*?\n  \{([^}]*)\}', code, re.S)
names = set(re.findall(r'"(health|sense|changed|seen|heartbeat)"', block.group(1))) if block else set()
doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("### stores")
end = doc.find("### docs", start)
section = doc[start:end]
note = section[: section.find("| subcomando")]
rows = set(re.findall(r"^\| `stores ([a-z-]+)`", section, re.M))
bad = []
for n in sorted(names):
    if n not in rows:
        bad.append("falta fila " + n)
    if "`" + n + "`" not in note and ("stores " + n) not in note:
        bad.append("la nota no nombra " + n)
for retired in ("init", "check", "verify", "show", "update", "reconcile", "link", "unlink", "links"):
    if "`" + retired + "`" not in note:
        bad.append("la nota no marca retirado " + retired)
print("vigentes en código:", sorted(names))
print("fallos:", bad)
sys.exit(1 if bad else 0)
