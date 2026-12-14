#!/usr/bin/env python3
"""Compare the board kimun generates from its propositions with `deskops view board`.

  compare_board.py --generated FILE --view-json FILE
"""
import argparse
import collections
import json
import re


def read_generated(path):
    rows = collections.OrderedDict()
    for line in open(path):
        m = re.match(r"^- (\S+) · (\S+) · (task-\S+) · (.*)$", line.rstrip("\n"))
        if m:
            rows[m.group(3)] = {"node": m.group(1), "status": m.group(2),
                                "title": m.group(4)}
    return rows


def read_view(path):
    rows = {}
    for col in json.load(open(path))["columns"]:
        for t in col["tasks"]:
            rows[t["id"]] = {"node": col["node"], "status": t.get("status"),
                             "title": t.get("title")}
    return rows


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--generated", required=True)
    ap.add_argument("--view-json", required=True)
    ap.add_argument("--errors-json", help="the same view JSON; its errors are read too")
    a = ap.parse_args()
    gen, view = read_generated(a.generated), read_view(a.view_json)
    raw_errors = (json.load(open(a.errors_json or a.view_json)).get("errors") or [])
    errors = {e.get("reference"): e.get("cause") for e in raw_errors}
    by_id = {}
    for e in raw_errors:
        ref = str(e.get("reference") or "")
        if ref.startswith("desk/tasks/"):
            by_id[ref.rsplit("/", 1)[-1][:-3]] = e.get("cause")
    only_gen = sorted(set(gen) - set(view))
    only_view = sorted(set(view) - set(gen))
    diffs = [(k, gen[k], view[k]) for k in sorted(set(gen) & set(view))
             if (gen[k]["node"], gen[k]["status"], gen[k]["title"])
             != (view[k]["node"], view[k]["status"], view[k]["title"])]
    print(f"generated: {len(gen)} tasks · deskops view: {len(view)} tasks")
    print(f"comunes: {len(set(gen) & set(view))} · solo generado: {len(only_gen)} · "
          f"solo vista: {len(only_view)} · distintos: {len(diffs)}")
    if only_gen:
        print("\nsolo en el generado (causa en la vista de deskops):")
        for k in only_gen:
            print(f"- {k} ({gen[k]['node']} · {gen[k]['status']}): "
                  f"{by_id.get(k) or 'sin causa registrada'}")
        print("  (las referencias del Board a archivos de tarea ausentes; "
              "deskops view board las lista en `errors`)")
    if only_view:
        print("\nsolo en la vista de deskops:")
        for k in only_view:
            print(f"- {k} {view[k]}")
    if diffs:
        print("\ndistintos:")
        for k, g, v in diffs:
            print(f"- {k}: generado {g} · vista {v}")
    print("\nlas 6 referencias sin archivo, según la vista:")
    for ref, cause in sorted(errors.items()):
        if str(ref).startswith("desk/tasks/"):
            print(f"- {ref}: {cause}")


if __name__ == "__main__":
    main()
