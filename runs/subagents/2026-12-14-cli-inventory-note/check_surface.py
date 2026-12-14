#!/usr/bin/env python3
"""The note in docs/v2/06 lists the current groups; kimun --help must show exactly those."""
import re
import sys

help_text = open("runs/subagents/2026-12-14-cli-inventory-note/help.txt").read()
lines = help_text.split("\n")
current = ["eval", "repl", "plugins", "types", "pkg", "sparql", "vocab", "view",
           "stores", "include", "extract", "render", "validate", "fields",
           "declare", "serve", "mcp", "code"]
retired = ["docs", "models", "edges", "graph", "predicates", "corpus",
           "sections", "semantic", "find", "legacy", "knowledge"]
bad = []
for g in current:
    if not any(re.search(r"\b" + g + r"\b", ln) for ln in lines):
        bad.append(("falta", g))
for g in retired:
    if any(re.match(r"^\s+" + g + r"\b", ln) for ln in lines):
        bad.append(("retirado aún en --help", g))
print("vigentes comprobados:", len(current))
print("retirados comprobados:", len(retired))
print("fallos:", bad)
sys.exit(1 if bad else 0)
