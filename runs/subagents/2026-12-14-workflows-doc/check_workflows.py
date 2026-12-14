#!/usr/bin/env python3
"""08 §6 matches the steps in the two workflow files."""
import sys
import yaml

doc = open("docs/v2/08-distribucion.md").read()
start = doc.find("## 6. Workflows y gobernanza")
end = doc.find("## 7.", start)
s = doc[start:end]
y = yaml.safe_load(open(".github/workflows/release.yml"))
jobs = y["jobs"]
sel = []
runs = [st.get("run") or "" for j in jobs.values() for st in j.get("steps", [])]
bad = []
for needle in ("bb pod", "bb semantic-env", "bb test-python", "bb oracle",
               "-- --version | grep", "environment: release"):
    if needle not in s:
        bad.append("doc no menciona " + needle)
if set(jobs) != {"pod", "build", "publish"}:
    bad.append("jobs: " + str(list(jobs)))
if len(jobs["pod"]["strategy"]["matrix"]["include"]) != 5:
    bad.append("matriz de pods != 5")
if not any("bb test-python" in r for r in runs):
    bad.append("release.yml no corre bb test-python")
if "bb --jar target/kimun.jar --version" in s:
    bad.append("doc repite el smoke viejo sin --")
print("fallos:", bad)
sys.exit(1 if bad else 0)
