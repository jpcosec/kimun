#!/usr/bin/env python3
import sys

doc = open("docs/v2/06-superficies-y-cli.md").read()
arch = open("docs/archive/v2/06-cli-retirada-2026-10-09.md").read()
start = doc.find("## 5. Mapeo sldb v1")
end = doc.find("## 6.", start)
s5 = doc[start:end]
bad = []
if "| `stores init`" in s5:
    bad.append("06 §5 sigue con la tabla v1")
if "archived" not in s5 and "archivado" not in s5:
    bad.append("06 §5 no remite al archivo")
if "| `stores init`" not in arch:
    bad.append("el archivo no tiene la tabla")
print("fallos:", bad)
sys.exit(1 if bad else 0)
