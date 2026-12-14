#!/usr/bin/env python3
"""Compares 06's fields subcommands with face/cli/commands/fields.cljc."""
import re
import sys

code = open("src/kimun/face/cli/commands/fields.cljc").read()
block = re.search(r'\(def commands.*?\n  \{([^}]*)\}', code, re.S)
subs = set(re.findall(r'"([a-z]+)"', block.group(1))) if block else set()

doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("### fields")
end = doc.find("### sections", start)
section = doc[start:end]
missing = sorted(s for s in subs if ("`" + s + "`" not in section and ("fields " + s) not in section))
print("código:", sorted(subs), "· en el doc:", sorted(subs))
print("faltan en doc:", missing)
sys.exit(0 if not missing else 1)
