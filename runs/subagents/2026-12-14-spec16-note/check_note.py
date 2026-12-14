#!/usr/bin/env python3
import sys

t = open("docs/v2/16-modelos-como-subgrafos.md").read()
need = ["Nota 2026-12-14", "2026-12-02", "kimun.lib.models", "def-projection", "17-estandares.md §5"]
bad = [n for n in need if n not in t]
print("faltan:", bad)
sys.exit(1 if bad else 0)
