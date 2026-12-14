#!/usr/bin/env python3
"""Every module named in 05 §1 exists under src/kimun, and the store words are gone."""
import os
import re
import sys

doc = open("docs/v2/05-estado.md").read()
start = doc.find("## 1. Qué hay hoy")
end = doc.find("## 2. Medidas")
section = doc[start:end]
mods = set()
for m in re.findall(r"`([a-z]+\.[a-z.]+)(?:\.\*)?`", section):
    mods.add(m.rstrip("."))
bad = []
for m in sorted(mods):
    if not m.startswith(("kernel.", "lib.", "ops.", "face.")):
        continue
    rel = m.replace(".", "/")
    cands = [f"src/kimun/{rel}.cljc", f"src/kimun/{rel}.clj",
             f"src/kimun/{rel}.cljs"]
    if not any(os.path.isfile(c) for c in cands) and not os.path.isdir(f"src/kimun/{rel}"):
        bad.append(m)
for word in ("formato 4", "pool de nodos", "Merkle", "revisiones inmutables"):
    if word in section:
        bad.append("sigue: " + word)
print("módulos comprobados:", len([m for m in mods if m.startswith(("kernel.", "lib.", "ops.", "face."))]))
print("fallos:", bad)
sys.exit(1 if bad else 0)
