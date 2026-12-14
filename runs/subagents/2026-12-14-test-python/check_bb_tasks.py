#!/usr/bin/env python3
"""Compares 08 §3 with the tasks declared in bb.edn."""
import re
import sys

bb = open("bb.edn").read()
tasks = set(re.findall(r"^  ([a-z-]+) \{", bb, re.M))
doc = open("docs/v2/08-distribucion.md").read()
start = doc.find("## 3. Tareas de `bb.edn`")
end = doc.find("## 4. Layout de release", start)
rows = set(re.findall(r"^\| `bb ([a-z-]+)", doc[start:end], re.M))
print("bb.edn:", sorted(tasks), "· doc:", sorted(rows))
print("faltan en doc:", sorted(tasks - rows), "· sobran:", sorted(rows - tasks))
sys.exit(0 if tasks == rows else 1)
