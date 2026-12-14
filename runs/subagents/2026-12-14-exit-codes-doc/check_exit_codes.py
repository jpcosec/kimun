#!/usr/bin/env python3
"""06 §1 exit-code table matches face/errors.cljc (namespaces and typed errors)."""
import re
import sys

code = open("src/kimun/face/errors.cljc").read()
ns_block = re.search(r"exit-by-namespace\n  \{(.*?)\}\)", code, re.S).group(1)
by_ns = re.findall(r'"([a-z-]+)"\s+(\d)', ns_block)
type_block = re.search(r"exit-by-type\n  \{(.*?)\}\)", code, re.S).group(1)
by_type = re.findall(r":([a-z0-9-]+/[a-z0-9-]+)\s+(\d)", type_block)
doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("| exit | cuándo |")
end = doc.find("\n\n", start)
rows = doc[start:end]
by_row = {}
for line in rows.split("\n"):
    m = re.match(r"\| (\d+) \| (.*) \|", line)
    if m:
        by_row[m.group(1)] = m.group(2)
bad = []
for ns, ex in by_ns:
    if "`" + ns + "`" not in by_row.get(ex, ""):
        bad.append(f"namespace {ns} -> {ex}")
for t, ex in by_type:
    if t == "plan/rejected":
        continue
    if (":" + t) not in by_row.get(ex, "") and ("*" + t.split("/")[-1] not in by_row.get(ex, "")):
        bad.append(f"type :{t} -> {ex}")
print("namespaces:", len(by_ns), "· tipos:", len(by_type), "· fallos:", bad)
sys.exit(1 if bad else 0)
