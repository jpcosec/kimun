#!/usr/bin/env python3
"""Both workflows run bb test-python and stay valid YAML."""
import sys
import yaml

bad = []
for f in (".github/workflows/ci.yml", ".github/workflows/release.yml"):
    d = yaml.safe_load(open(f))
    steps = [st.get("run") for j in d.get("jobs", {}).values() for st in j.get("steps", [])]
    if not any(s and "bb test-python" in s for s in steps):
        bad.append(f + ": no corre bb test-python")
    print(f, "ok" if f not in " ".join(bad) else "FALLA")
print("fallos:", bad)
sys.exit(1 if bad else 0)
