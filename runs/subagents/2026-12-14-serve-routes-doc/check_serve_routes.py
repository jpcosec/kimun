#!/usr/bin/env python3
"""Compares 06's serve route table with face/http/routes.cljc."""
import re
import sys

code = open("src/kimun/face/http/routes.cljc").read()
table = code[code.find("(def routes"):]
routes = set()
for m in re.finditer(r'\{:method :(get|post) :path "([^"]+)"', table):
    routes.add((m.group(1).upper(), m.group(2)))

doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("## 4. Rutas de `serve`")
end = doc.find("## 5. Mapeo", start)
documented = set()
for line in doc[start:end].split("\n"):
    m = re.match(r"\| (GET|POST) \| (.*?) \|", line)
    if not m:
        continue
    for path in re.findall(r"`(/[^`]*)`", m.group(2)):
        documented.add((m.group(1), path))

print("rutas en el código:", len(routes), "· en la tabla:", len(documented))
print("faltan en la tabla:", sorted(routes - documented))
print("sobran en la tabla:", sorted(documented - routes))
sys.exit(0 if routes == documented else 1)
