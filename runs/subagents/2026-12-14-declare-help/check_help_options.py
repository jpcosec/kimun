#!/usr/bin/env python3
"""Every option of the declare group appears in kimun --help."""
import re
import subprocess
import sys

opts = []
for path, end in (("src/kimun/face/cli/commands/declare.cljc", "(def project-dir"),
                  ("src/kimun/face/cli/commands/pkg.cljc", "(def commands")):
    code = open(path).read()
    spec = code[code.find("(def spec"):code.find(end)]
    opts += ["--" + o for o in re.findall(r"^\s+:([a-z-]+)\s+\{", spec, re.M)]
opts = sorted(set(opts))
help_text = subprocess.run(["bin/kimun", "--help"], capture_output=True, text=True).stdout
missing = [o for o in opts if o not in help_text]
print("opciones:", opts)
print("faltan en --help:", missing)
sys.exit(1 if missing else 0)
