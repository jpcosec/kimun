#!/usr/bin/env python3
"""Checks 13-include against face/cli/commands/include.cljc and lib/declare/include.cljc."""
import re
import sys

code = open("src/kimun/face/cli/commands/include.cljc").read()
block = re.search(r'\(def commands.*?\n  \{([^}]*)\}', code, re.S)
subs = set(re.findall(r'"([a-z]+)"', block.group(1))) if block else set()
lib = open("src/kimun/lib/declare/include.cljc").read()
keys = set(re.findall(r":(include/version|store|models|documents|force|exclude)\b", lib))
doc = open("docs/v2/13-include.md").read()
bad = []
for s in subs:
    if ("include " + s) not in doc and ("`" + s + "`") not in doc:
        bad.append("falta: include " + s)
for k in keys:
    if ":" + k not in doc:
        bad.append("falta la clave :" + k)
for old in ("build", "status"):
    lines = [ln for ln in doc.split("\n") if "include " + old in ln]
    if not lines or all("retir" not in ln for ln in lines):
        bad.append("no se marca retirado: include " + old)
print("subcomandos:", sorted(subs), "· claves:", sorted(keys))
print("fallos:", bad)
sys.exit(1 if bad else 0)
