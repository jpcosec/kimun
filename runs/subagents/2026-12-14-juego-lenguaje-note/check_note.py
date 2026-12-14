#!/usr/bin/env python3
import sys

t = open("docs/v2/14-juego-del-lenguaje.md").read()
bad = [n for n in ("Nota 2026-12-14", "2026-12-02", "05-estado.md §1", "D-G") if n not in t]
print("faltan:", bad)
sys.exit(1 if bad else 0)
