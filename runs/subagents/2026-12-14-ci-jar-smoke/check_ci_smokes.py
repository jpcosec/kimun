#!/usr/bin/env python3
"""The jar and bundle smoke steps require kimun's own version envelope."""
import sys
import yaml

need = {
    ".github/workflows/ci.yml": '-- --version | grep -q \'"command" *: *"version"\'',
    ".github/workflows/release.yml": 'bin/kimun --version | grep -q \'"command" *: *"version"\'',
}
bad = []
for f, needle in need.items():
    d = yaml.safe_load(open(f))
    runs = [st.get("run") or "" for j in d.get("jobs", {}).values() for st in j.get("steps", [])]
    if not any(needle in r for r in runs):
        bad.append(f)
    print(f, "ok" if f not in bad else "FALLA")
print("fallos:", bad)
sys.exit(1 if bad else 0)
