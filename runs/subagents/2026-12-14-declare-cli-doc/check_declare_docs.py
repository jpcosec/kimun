#!/usr/bin/env python3
"""Checks 06's declare table against face/cli/commands/declare.cljc."""
import re
import sys

doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("### declare")
end = doc.find("\n### serve", start)
section = doc[start:end]
rows = re.findall(r"^\| `declare ([a-z]+)`", section, re.M)

code = open("src/kimun/face/cli/commands/declare.cljc").read()
dispatch = re.search(r'\{"read".*?\}', code, re.S)
subs = re.findall(r'"([a-z]+)"', dispatch.group(0)) if dispatch else []
spec = code[code.find("(def spec"):code.find("(def project-dir")]
options = sorted(set("--" + o for o in re.findall(r"^   :([a-z-]+) \{", spec, re.M)))
missing_cmds = sorted(set(subs) - set(rows))
extra_cmds = sorted(set(rows) - set(subs))
missing_opts = [o for o in options if o not in section]
print("subcomandos doc:", rows)
print("subcomandos código:", subs)
print("faltan en doc:", missing_cmds, "· sobran:", extra_cmds)
print("opciones del grupo fuera de la sección:", missing_opts)
sys.exit(0 if not missing_cmds and not extra_cmds and not missing_opts else 1)
