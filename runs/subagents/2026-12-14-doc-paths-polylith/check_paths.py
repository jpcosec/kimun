#!/usr/bin/env python3
"""Checks that every backticked components/ or bases/ path in live docs exists."""
import glob, os, re, sys
bad = []
total = 0
for p in sorted(glob.glob("docs/v2/**/*.md", recursive=True)):
    if "/drafts/" in p or "/archive/" in p:
        continue
    s = open(p).read()
    for m in re.finditer(r"`((?:components|bases)/[^`]+)`", s):
        tok = m.group(1).split(":")[0]
        if any(ch in tok for ch in "<>* "):
            continue
        tok = tok.rstrip(".,;")
        total += 1
        if not os.path.exists(tok):
            bad.append((p, tok))
print("live docs paths:", total, "missing:", len(bad))
for b in bad:
    print("MISSING", *b)
sys.exit(1 if bad else 0)
