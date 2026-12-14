#!/usr/bin/env python3
import sys

t = open("docs/v2/01-orden-filosofico.md").read()
bad = [n for n in ("Nota 2026-12-14", "2026-12-02", "00-nucleo.md", "05-estado.md §1") if n not in t]
print("faltan:", bad)
sys.exit(1 if bad else 0)
