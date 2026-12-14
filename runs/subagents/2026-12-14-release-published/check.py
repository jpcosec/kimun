#!/usr/bin/env python3
import sys

r = open("README.md").read()
d = open("docs/v2/08-distribucion.md").read()
bad = []
if "There is no published release" in r:
    bad.append("README sigue sin release")
if "v2.0.0-alpha.2" not in r or "v2.0.0-alpha.2" not in d:
    bad.append("falta alpha.2")
if "no pod has been published yet" in r:
    bad.append("README dice que no hay pod publicado")
if "ningún pod\n  publicado" in d:
    bad.append("08 dice que no hay pod publicado")
print("fallos:", bad)
sys.exit(1 if bad else 0)
