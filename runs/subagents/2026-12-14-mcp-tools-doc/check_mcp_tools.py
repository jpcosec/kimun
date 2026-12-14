#!/usr/bin/env python3
"""Checks that the MCP tool table of docs/v2/06 matches kimun.face.mcp/tools."""
import re
import sys

doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("| Herramienta | Argumentos | Comando |")
end = doc.find("\n\n", start)
rows = re.findall(r"^\| `(kimun_[a-z_]+)`", doc[start:end], re.M)
code = open("src/kimun/face/mcp.cljc").read()
names = re.findall(r':name "(kimun_[a-z_]+)"', code)
print(f"tabla: {len(rows)} · servidor: {len(names)}")
print("faltan en la tabla:", sorted(set(names) - set(rows)))
print("sobran en la tabla:", sorted(set(rows) - set(names)))
sys.exit(0 if len(rows) == len(names) and set(rows) == set(names) else 1)
