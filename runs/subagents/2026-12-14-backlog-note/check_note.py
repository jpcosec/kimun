#!/usr/bin/env python3
import sys

t = open("docs/v2/12-ecosistema-y-pendientes.md").read()
need = ["Nota 2026-12-14", "2026-12-02", "05-estado.md §1", "06-superficies-y-cli.md §6", "desk/"]
bad = [n for n in need if n not in t]
print("faltan:", bad)
sys.exit(1 if bad else 0)
