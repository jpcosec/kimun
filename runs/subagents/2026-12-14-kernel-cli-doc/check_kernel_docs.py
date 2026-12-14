#!/usr/bin/env python3
"""Checks the kernel/plugins section of 06 covers every current subcommand."""
import sys

doc = open("docs/v2/06-superficies-y-cli.md").read()
start = doc.find("### kernel y plugins")
end = doc.find("### stores", start)
section = doc[start:end]
expected = ["eval [", "repl [", "plugins list", "plugins show", "types list",
            "types check", "types compact", "pkg check", "pkg list", "pkg new",
            "sparql QUERY", "vocab check", "vocab compile", "view export", "code catalog", "code eval"]
missing = [e for e in expected if e not in section]
print("esperados:", len(expected), "· faltan:", missing)
sys.exit(1 if missing else 0)
