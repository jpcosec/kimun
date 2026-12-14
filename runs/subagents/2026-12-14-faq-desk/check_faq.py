#!/usr/bin/env python3
"""The FAQ says the desk is a deskops desk and no longer says include build/bb desk."""
import sys

faq = open("docs/faq.md").read()
bad = []
for old in ("include build", "bb desk", "not used in this repository"):
    if old in faq:
        bad.append("sigue: " + old)
for need in ("deskops desk", "`deskops` CLI", "deskops doctor"):
    if need not in faq:
        bad.append("falta: " + need)
print("fallos:", bad)
sys.exit(1 if bad else 0)
