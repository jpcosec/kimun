#!/usr/bin/env python3
import sys

t = open("docs/v2/06-superficies-y-cli.md").read()
start = t.find("## 1. Envelope")
end = t.find("## 2.", start)
s = t[start:end]
bad = []
for need in ("salvo los dos", "`stores heartbeat`", "`mcp`", "JSON-RPC"):
    if need not in s:
        bad.append("falta " + need)
if "Es el único comando" in s:
    bad.append("sigue diciendo único")
print("fallos:", bad)
sys.exit(1 if bad else 0)
