#!/usr/bin/env python3
"""The release.edn keys shown in 08 §5 are the real ones."""
import re
import sys

keys = {"version", "bb", "platforms", "sha256", "pods"}
code = open("release.edn").read()
doc = open("docs/v2/08-distribucion.md").read()
start = doc.find("## 5. `release.edn`")
end = doc.find("## 6.", start)
section = doc[start:end]
missing_code = sorted(k for k in keys if ":" + k not in code)
missing_doc = sorted(k for k in keys if ":" + k not in section)
print("claves:", sorted(keys))
print("faltan en release.edn:", missing_code, "· en doc §5:", missing_doc)
sys.exit(1 if missing_code or missing_doc else 0)
