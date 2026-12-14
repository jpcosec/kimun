#!/usr/bin/env python3
"""The 18 §6 wrapper table names exist in python/kimun with compatible parameters."""
import inspect
import sys

sys.path.insert(0, "python")
from kimun import declare, include, models, packages, serve  # noqa: E402

doc = open("docs/v2/18-superficie-para-consumidores.md").read()
start = doc.find("## 6. Envoltorio Python")
end = doc.find("## 7.", start)
section = doc[start:end]
bad = []
checks = {
    models: ["extract", "render", "validate"],
    declare: ["read", "add", "remove", "anchors", "terms", "about", "members", "generate", "preview"],
    include: ["check", "plan"],
    packages: ["check", "list", "mount"],
}
for mod, names in checks.items():
    for n in names:
        f = getattr(mod, n, None)
        if f is None:
            bad.append(f"falta {mod.__name__}.{n}")
        elif n not in section:
            bad.append(f"doc no nombra {mod.__name__}.{n}")
for n in ["health", "sense", "schema", "types", "graph", "documents", "ast", "extract",
          "render", "eval_", "query", "save", "apply_changes"]:
    if not hasattr(serve.Client, n):
        bad.append("falta Client." + n)
    elif (n + "(") not in section:
        bad.append("doc no nombra Client." + n)
sig = str(inspect.signature(models.extract))
if "document" not in sig or "model" not in sig or "extract(document, model)" not in section:
    bad.append("models.extract signature mismatch: " + sig)
if str(inspect.signature(include.plan)).startswith("(paths") and "plan(paths, project=None)" not in section:
    bad.append("include.plan signature mismatch")
print("fallos:", bad)
sys.exit(1 if bad else 0)
