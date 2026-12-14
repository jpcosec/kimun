#!/usr/bin/env python3
import sys

t = open("docs/v2/06-superficies-y-cli.md").read()
s1 = t[: t.find("## 2.")]
bad = []
if "store/corrupt" in s1:
    bad.append("sigue el error retirado store/corrupt en §1")
if ":store nil" not in s1:
    bad.append("falta :store nil en el ejemplo")
print("fallos:", bad)
sys.exit(1 if bad else 0)
