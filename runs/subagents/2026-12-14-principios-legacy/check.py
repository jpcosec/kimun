#!/usr/bin/env python3
import sys

t = open("docs/v2/principios.md").read()
legacy = [ln for ln in t.split("\n") if "legacy" in ln]
bad = []
if len(legacy) != 1 or "retiró" not in legacy[0]:
    bad.append("legacy: " + str(legacy))
if "2026-12-02" not in t:
    bad.append("falta la fecha de retiro")
print("fallos:", bad)
sys.exit(1 if bad else 0)
