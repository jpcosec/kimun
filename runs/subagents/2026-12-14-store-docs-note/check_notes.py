#!/usr/bin/env python3
"""10 and 07 carry the retirement note with the date and the pointer."""
import sys

bad = []
for path in ("docs/v2/10-escala.md", "docs/v2/07-modelos-como-nodos.md"):
    text = open(path).read()
    if "Nota 2026-12-14 — documento histórico" not in text:
        bad.append(path + ": falta la nota")
    if "2026-12-02" not in text:
        bad.append(path + ": falta la fecha de retiro")
    if "05-estado.md" not in text:
        bad.append(path + ": no remite a 05-estado")
print("comprobados: 2 documentos · fallos:", bad)
sys.exit(1 if bad else 0)
