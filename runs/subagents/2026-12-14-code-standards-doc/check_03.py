#!/usr/bin/env python3
import sys

t = open("docs/v2/03-estandares-de-codigo.md").read()
bad = []
if "test/kimun/legacy" in t:
    bad.append("sigue el generador legacy")
for m in ("`scxml`", "`pkg`", "`code`", "`detector`", "`detector`", "TextSegmenter", "test_util.cljc"):
    if m not in t:
        bad.append("falta " + m)
legacy = [ln for ln in t.split("\n") if "legacy" in ln]
if len(legacy) != 1 or "retiró" not in legacy[0]:
    bad.append("menciones a legacy inesperadas: " + str(legacy))
print("fallos:", bad)
sys.exit(1 if bad else 0)
