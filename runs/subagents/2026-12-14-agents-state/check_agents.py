#!/usr/bin/env python3
"""AGENTS' direction paragraph no longer denies what exists."""
import sys

t = open("AGENTS.md").read()
bad = []
for stale in ("wip/leer", "code nodes, the replacement of the old store",
              "the `G` layer do not exist", "traspaso-2026-11-17"):
    if stale in t:
        bad.append("sigue: " + stale)
for need in ("retired on", "readers by class", "packages and rings", "tree-sitter pod",
             "D-G", "05-estado.md §1"):
    if need not in t:
        bad.append("falta: " + need)
print("fallos:", bad)
sys.exit(1 if bad else 0)
