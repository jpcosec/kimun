#!/usr/bin/env python3
"""The retired CLI sections are out of 06 and in the archive; current ones stay."""
import sys

doc = open("docs/v2/06-superficies-y-cli.md").read()
archive = open("docs/archive/v2/06-cli-retirada-2026-10-09.md").read()
retired = ["### docs", "### models", "### find", "### corpus", "### rebuild-indexes",
           "### edges", "### predicates", "### graph", "### sections", "### semantic"]
current = ["### kernel y plugins", "### stores", "### include", "### extract",
           "### fields", "### declare", "### serve", "### mcp"]
bad = []
for h in retired:
    if h in doc:
        bad.append("sigue en 06: " + h)
    if h not in archive:
        bad.append("falta en el archivo: " + h)
for h in current:
    if h not in doc:
        bad.append("falta en 06: " + h)
if "## 2. El store `.kimun/` (formato 4" in doc:
    bad.append("06 todavía tiene la sección del formato 4")
if "formato 4" not in archive:
    bad.append("el archivo no conserva el formato 4")
print("retirados:", len(retired), "· vigentes:", len(current))
print("fallos:", bad)
sys.exit(1 if bad else 0)
