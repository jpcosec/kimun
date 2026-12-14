#!/usr/bin/env python3
"""Performance budget of kimun over this repository's own desk (328 Markdown files).

Run from the main checkout, holding the machine-wide bb lock:

    flock /tmp/kimun-bb.lock python3 scripts/bench/desk_budget.py [--out FILE]

The project measured is HEAD, checked out in a detached `git worktree` under a fresh
`mktemp -d` directory, so editing a desk file never touches the working copy. The code
measured is the one of this checkout (`bin/kimun`, including uncommitted changes). Every
`bin/kimun` call goes through `~/bin/memcap` (3 GB).

Steps, each timed in wall-clock seconds:

- `cold_local`      `declare read` without a resident (KIMUN_NO_RESIDENT=1), empty caches
- `resident_first`  first `declare read` through the resident (starts it)
- `resident_warm`   median of three more `declare read`
- `query_warm`      median of three `eval --memory` Datalog queries (count of propositions)
- `edit_read`       `declare read` after appending one line to one desk file
- `edit_query`      the Datalog query after that edit

Each step has a loose budget in seconds (`KIMUN_BUDGET_<STEP>` overrides it) and two
ratios between steps of the same run, which machine load does not move
(`KIMUN_RATIO_<NUM>_OVER_<DEN>` overrides them). Prints
a JSON report (also to `--out`) and exits 1 when any step is over its budget, 2 when a
command fails. At the end it stops the worktree's resident and removes the worktree.
"""

from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import statistics
import subprocess
import sys
import tempfile
import time

REPO = Path(__file__).resolve().parents[2]
KIMUN = str(REPO / "bin" / "kimun")
MEMCAP = str(Path.home() / "bin" / "memcap")
POD = REPO / "pods" / "treesitter" / "target" / "release" / "pod-kimun-treesitter"
QUERY = "(count (d-q '[:find ?p :where [?p :prop/r _]]))"
EDITED = "desk/tasks/Board.md"

# Absolute budgets (seconds) are loose: wall-clock doubles when the machine is busy.
DEFAULT_BUDGETS = {
    "cold_local": 40.0,
    "resident_first": 50.0,
    "resident_warm": 6.0,
    "query_warm": 8.0,
    "edit_read": 12.0,
    "edit_query": 8.0,
}

# Ratio budgets compare two steps of the same run, so machine load cancels out: work
# after editing one file must cost about what the same warm request costs without it.
# edit_read is 2.5x today because `declare read` after an edit rebuilds its whole
# envelope (debt, see runs/subagents/2026-12-09-ratchet-y-workspace/REPORT.md).
DEFAULT_RATIOS = {
    "edit_query/query_warm": 1.6,
    "edit_read/resident_warm": 3.0,
}

# A ratio of two small times is noise (0.2 s against 0.4 s is 2x), so a step is over its
# ratio budget only when num > ratio * den + RATIO_SLACK seconds.
RATIO_SLACK = float(os.environ.get("KIMUN_RATIO_SLACK", "0.5"))


def ratios() -> dict[str, float]:
    return {k: float(os.environ.get("KIMUN_RATIO_" + k.upper().replace("/", "_OVER_"), v))
            for k, v in DEFAULT_RATIOS.items()}


def budgets() -> dict[str, float]:
    return {k: float(os.environ.get(f"KIMUN_BUDGET_{k.upper()}", v)) for k, v in DEFAULT_BUDGETS.items()}


def kimun(root: Path, args: list[str], env_extra: dict[str, str] | None = None) -> tuple[float, dict]:
    env = dict(os.environ)
    if POD.exists():
        env["KIMUN_POD"] = str(POD)
    env.update(env_extra or {})
    cmd = [MEMCAP, "3", KIMUN, *args] if Path(MEMCAP).exists() else [KIMUN, *args]
    t0 = time.monotonic()
    p = subprocess.run(cmd, cwd=root, env=env, capture_output=True, text=True)
    dt = time.monotonic() - t0
    try:
        out = json.loads(p.stdout)
    except json.JSONDecodeError:
        out = None
    if p.returncode != 0 or not (out and out.get("ok")):
        raise RuntimeError(f"`kimun {' '.join(args)}` failed ({p.returncode}): {p.stderr[-2000:] or p.stdout[-2000:]}")
    return dt, out


def median_of(n: int, f) -> tuple[float, list[float]]:
    xs = [f() for _ in range(n)]
    return statistics.median(xs), xs


def run(root: Path, edited_rel: str = EDITED) -> dict:
    report: dict = {"steps": {}, "samples": {}}
    steps = report["steps"]
    steps["cold_local"], _ = kimun(root, ["declare", "read"], {"KIMUN_NO_RESIDENT": "1"})
    steps["resident_first"], _ = kimun(root, ["declare", "read"])
    steps["resident_warm"], report["samples"]["resident_warm"] = median_of(
        3, lambda: kimun(root, ["declare", "read"])[0])
    steps["query_warm"], report["samples"]["query_warm"] = median_of(
        3, lambda: kimun(root, ["eval", "--memory", QUERY])[0])
    _, q = kimun(root, ["eval", "--memory", QUERY])
    report["propositions"] = q["data"]["value"]
    edited = root / edited_rel
    edited.write_text(edited.read_text() + "\n<!-- desk_budget edit -->\n")
    steps["edit_read"], _ = kimun(root, ["declare", "read"])
    steps["edit_query"], q2 = kimun(root, ["eval", "--memory", QUERY])
    report["propositions_after_edit"] = q2["data"]["value"]
    return report


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--out", help="also write the JSON report to this file")
    ap.add_argument("--project", help="measure this directory instead of a worktree of HEAD; it must be a "
                    "disposable copy (the run edits a file in it and leaves a resident to stop)")
    ap.add_argument("--edited", default=EDITED, help=f"file the edit steps touch (default {EDITED})")
    a = ap.parse_args()
    if a.project:
        return main_project(Path(a.project).resolve(), a)
    md = subprocess.run(["git", "-C", str(REPO), "ls-files", "desk/*.md", "desk/**/*.md"],
                        capture_output=True, text=True, check=True).stdout.split()
    tmp = Path(tempfile.mkdtemp(prefix="kimun-desk-budget-"))
    root = tmp / "project"
    subprocess.run(["git", "-C", str(REPO), "worktree", "add", "--detach", str(root), "HEAD"],
                   capture_output=True, text=True, check=True)
    code = 0
    try:
        report = run(root, a.edited)
    except RuntimeError as e:
        report, code = {"error": str(e)}, 2
    finally:
        try:
            kimun(root, ["resident", "stop"])
        except RuntimeError:
            pass
        subprocess.run(["git", "-C", str(REPO), "worktree", "remove", "--force", str(root)],
                       capture_output=True, text=True)
        tmp.rmdir()
    b = budgets()
    report.update({
        "desk_markdown_files": len(set(md)),
        "head": subprocess.run(["git", "-C", str(REPO), "rev-parse", "--short", "HEAD"],
                               capture_output=True, text=True).stdout.strip(),
        "budgets": b,
    })
    if code == 0:
        over = {k: round(v, 2) for k, v in report["steps"].items() if v > b[k]}
        r = ratios()
        got = {}
        for k in r:
            num, den = k.split("/")
            got[k] = round(report["steps"][num] / report["steps"][den], 2)
        report["ratios"] = got
        report["ratio_budgets"] = r
        over.update({k: v for k, v in got.items()
                     if report["steps"][k.split("/")[0]] > r[k] * report["steps"][k.split("/")[1]] + RATIO_SLACK})
        report["ratio_slack"] = RATIO_SLACK
        report["steps"] = {k: round(v, 2) for k, v in report["steps"].items()}
        report["over_budget"] = over
        code = 1 if over else 0
    text = json.dumps(report, indent=2, sort_keys=True)
    print(text)
    if a.out:
        Path(a.out).write_text(text + "\n")
    return code


def main_project(root: Path, a) -> int:
    """Measures the disposable project `root` as is (no budgets: another corpus)."""
    md = [p for d in ("desk", ".sldb") for p in (root / d).rglob("*.md")] if root.exists() else []
    code = 0
    try:
        report = run(root, a.edited)
    except RuntimeError as e:
        report, code = {"error": str(e)}, 2
    finally:
        try:
            kimun(root, ["resident", "stop"])
        except RuntimeError:
            pass
    report["desk_markdown_files"] = len(md)
    report["project"] = str(root)
    report["kimun_head"] = subprocess.run(["git", "-C", str(REPO), "rev-parse", "--short", "HEAD"],
                                          capture_output=True, text=True).stdout.strip()
    if code == 0:
        report["steps"] = {k: round(v, 2) for k, v in report["steps"].items()}
    text = json.dumps(report, indent=2, sort_keys=True)
    print(text)
    if a.out:
        Path(a.out).write_text(text + "\n")
    return code


if __name__ == "__main__":
    sys.exit(main())
