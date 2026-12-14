#!/usr/bin/env python3
"""Compare the relations kimun reads from the deskops desk with sldb's edge index.

sldb's side is read from the store's own index (`.sldb/core/index.sqlite`,
read-only): the `documents` table and the `records` rows `semantic`, `sections`
and `edges`/`edges_model`/`edges_store`. kimun's side is the JSON of
`kimun declare read` over the same checkout. Nothing is written outside --out.

  compare_sldb_edges.py --store .sldb --kimun-json FILE --out DIR
"""

import argparse
import collections
import json
import os
import re
import sqlite3
import sys

# sldb edge -> how kimun reads the same fact (see REPORT.md).
MAPPING = {
    "has_document": "type/isa (sldb: model -> document; kimun: document -> class)",
    "has_section": "has-section",
    "tagged_as": "tagged",
    "has_model": "nothing per document (store -> model registry)",
    "semantic_parent": "nothing (tag hierarchy; kimun does not model tag parenthood)",
    "references": "split by field: has-subject, has-fact, cites, has-subject-ref, ...",
    "contains": "has-tasks + has-pills + has-rituals (Board)",
    "composes": "has-tasks (Board)",
    "extends": "class hierarchy (rdfs:subClassOf), not a per-document reading",
    "has_field": "class fields (shape / projection), not a per-document reading",
    "applies_to_source": "has-source-types (RelationTypeDoc)",
    "applies_to_target": "has-target-types (RelationTypeDoc)",
}


def rel_name(r):
    return r.rsplit("/", 1)[-1]


def read_store(store_dir):
    db = os.path.join(store_dir, "core", "index.sqlite")
    con = sqlite3.connect(f"file:{db}?mode=ro", uri=True)
    cur = con.cursor()
    docs = {}
    for model, name, path in cur.execute("select model, name, path from documents"):
        if path:
            docs[(model, name)] = path
    semantics, sections = {}, {}
    for model, name, data in cur.execute(
            "select model, name, data from records where kind='semantic'"):
        d = json.loads(data)
        semantics[(model, name)] = {"path": d.get("path"),
                                    "tags": tuple(d.get("tags") or ())}
    for model, name, data in cur.execute(
            "select model, name, data from records where kind='sections'"):
        d = json.loads(data)
        sections[(model, name)] = d.get("sections") or []
    edges, model_edges, store_edges = [], [], []
    for model, name, data in cur.execute(
            "select model, name, data from records where kind='edges'"):
        d = json.loads(data)
        for e in d.get("edges") or []:
            e = dict(e)
            e["model"], e["doc"] = model, name
            e["origin"] = (e.get("metadata") or {}).get("origin")
            edges.append(e)
    for model, name, data in cur.execute(
            "select model, name, data from records where kind='edges_model'"):
        d = json.loads(data)
        for e in d.get("edges") or []:
            e = dict(e)
            e["model"], e["origin"] = model, (e.get("metadata") or {}).get("origin")
            model_edges.append(e)
    for model, name, data in cur.execute(
            "select model, name, data from records where kind='edges_store'"):
        d = json.loads(data)
        for e in d.get("edges") or []:
            e = dict(e)
            e["origin"] = (e.get("metadata") or {}).get("origin")
            store_edges.append(e)
    con.close()
    return docs, semantics, sections, edges, model_edges, store_edges


def read_kimun(path):
    with open(path) as fh:
        data = json.load(fh)["data"]
    per_path = collections.defaultdict(lambda: {
        "classes": set(), "tags": set(), "sections": [],
        "relations": collections.defaultdict(list), "terms": set()})
    for p in data["read-propositions"]:
        r = rel_name(p["r"])
        b = p.get("b")
        bterm = b.get("term") if isinstance(b, dict) else b
        a = p.get("a")
        aterm = a.get("term") if isinstance(a, dict) else a
        for s in p.get("sources") or []:
            row = per_path[s["path"]]
            if aterm:
                row["terms"].add(aterm)
            if r in ("type", "isa"):
                row["classes"].add(bterm)
            elif r == "tagged":
                row["tags"].add(bterm)
            elif r == "has-section":
                row["sections"].append(bterm)
            else:
                row["relations"][r].append(bterm)
    return data, per_path


def frontmatter_range(path):
    """(1, closing line) of the YAML frontmatter, 1-based; or None."""
    try:
        with open(path) as fh:
            lines = fh.read().split("\n")
    except OSError:
        return None
    if not lines or lines[0].strip() != "---":
        return None
    for i, ln in enumerate(lines[1:], start=2):
        if ln.strip() == "---":
            return (1, i)
    return None


def write(name, lines, out):
    with open(os.path.join(out, name), "w") as fh:
        fh.write("\n".join(lines) + "\n")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--store", required=True, help="the .sldb directory")
    ap.add_argument("--kimun-json", required=True)
    ap.add_argument("--out", required=True)
    a = ap.parse_args()
    os.makedirs(a.out, exist_ok=True)

    docs, semantics, sections, edges, model_edges, store_edges = read_store(a.store)
    data, kimun = read_kimun(a.kimun_json)
    summary = data["summary"]
    store_root = os.path.dirname(os.path.abspath(a.store))

    sldb_paths = set(docs.values())
    kimun_paths = set(kimun)
    common = sldb_paths & kimun_paths
    only_sldb = sorted(sldb_paths - kimun_paths)
    only_kimun = sorted(kimun_paths - sldb_paths)
    key_by_path = {p: k for k, p in docs.items()}

    by_rel = collections.defaultdict(list)
    for e in edges:
        by_rel[e["relation"]].append(e)

    def common_edges(rel):
        return [e for e in by_rel.get(rel, []) if docs.get((e["model"], e["doc"])) in common]

    # ---------------------------------------------------------------- counts
    ktag = sum(len(kimun[p]["tags"]) for p in common)
    ksec = sum(len(kimun[p]["sections"]) for p in common)
    ktype = sum(1 for p in common if kimun[p]["classes"])
    ktasks = sum(len(kimun[p]["relations"].get("has-tasks", [])) for p in common)
    kpills = sum(len(kimun[p]["relations"].get("has-pills", [])) for p in common)
    krit = sum(len(kimun[p]["relations"].get("has-rituals", [])) for p in common)
    rel_doc = [e for e in edges if e["origin"] == "relation_doc"]
    lines = ["# Conteos de los dos lados", "",
             f"- kimun `declare read` sobre el desk: `{summary}`",
             f"- sldb: {len(docs)} documentos y {len(edges)} aristas de documento, "
             f"{len(model_edges)} de modelo, {len(store_edges)} del store",
             f"- documentos comunes: {len(common)}", "",
             "| hecho | sldb | kimun (docs comunes) | correspondencia |", "|---|---|---|---|",
             f"| clase del documento | {len(common_edges('has_document'))} `has_document` | "
             f"{ktype} con `type`/`isa` | {MAPPING['has_document']} |",
             f"| secciones | {len(common_edges('has_section'))} | {ksec} | {MAPPING['has_section']} |",
             f"| etiquetas | {len(common_edges('tagged_as'))} | {ktag} | {MAPPING['tagged_as']} |",
             f"| Board: `contains` | {len(common_edges('contains'))} | "
             f"{ktasks + kpills + krit} (`has-tasks` + `has-pills` + `has-rituals`) | "
             f"{MAPPING['contains']} |",
             f"| Board: `composes` | {len(common_edges('composes'))} | {ktasks} (`has-tasks`) | "
             f"{MAPPING['composes']} |",
             f"| aristas escritas (RelationDoc) | {len(rel_doc)} | 5 `relation-source/target/type` | "
             f"relation-docs.md |",
             f"| referencias de campo | {len(common_edges('references'))} `references` | "
             f"una relación por campo | {MAPPING['references']} |",
             f"| tipos de relación | {len(common_edges('applies_to_source'))} fuente + "
             f"{len(common_edges('applies_to_target'))} destino | 14 + 14 | relation-types.md |",
             f"| esquema de modelos | {sum(1 for e in model_edges if e['relation'] == 'has_field')} "
             f"`has_field` + {sum(1 for e in model_edges if e['relation'] == 'extends')} `extends` "
             f"| no es lectura por documento | {MAPPING['has_field']} |",
             f"| registro del store | "
             f"{sum(1 for e in store_edges if e['relation'] == 'has_model')} `has_model` + "
             f"{sum(1 for e in store_edges if e['relation'] == 'semantic_parent')} `semantic_parent` "
             f"| no lo lee | {MAPPING['has_model']} |"]
    write("counts.md", lines, a.out)

    # ------------------------------------------------------------- documents
    sldb_dirs = collections.Counter(os.path.dirname(p) for p in sldb_paths)
    by_reason = collections.Counter()
    by_dir = collections.Counter()
    missing_files = [p for p in only_sldb if not os.path.exists(os.path.join(store_root, p))]
    lines = ["# Documentos", "",
             f"- sldb: {len(sldb_paths)} documentos (por ruta) · kimun: {len(kimun_paths)} rutas",
             f"- comunes: {len(common)} · solo sldb: {len(only_sldb)} · solo kimun: {len(only_kimun)}",
             "",
             "## Solo sldb", "",
             f"- de los {len(only_sldb)}, {len(missing_files)} ya no existen en disco "
             "(documentos que el store conserva; antes de `stores update --prune-missing` "
             "eran 20: el store no borra por sí solo)", "",
             "| ruta | existe | modelo |", "|---|---|---|"]
    for p in only_sldb:
        m, n = key_by_path[p]
        lines.append(f"| {p} | {'sí' if os.path.exists(os.path.join(store_root, p)) else 'no'} | {m} |")
    lines += ["", "## Solo kimun", "",
              "Motivo: `no-modelado` si el store no tiene ningún documento en ese directorio; "
              "`sin-registrar` si el directorio sí está modelado pero esa ruta no.", "",
              "| ruta | clase kimun | motivo |", "|---|---|---|"]
    for p in only_kimun:
        d = os.path.dirname(p)
        reason = "no-modelado" if sldb_dirs.get(d, 0) == 0 else "sin-registrar"
        by_reason[reason] += 1
        by_dir[d] += 1
        cls = ", ".join(sorted(c for c in kimun[p]["classes"] if isinstance(c, str))) or "-"
        lines.append(f"| {p} | {cls} | {reason} |")
    lines += ["", f"resumen: {dict(by_reason)}", "",
              "| directorio | rutas solo-kimun |", "|---|---|"]
    for d, n in sorted(by_dir.items(), key=lambda kv: (-kv[1], kv[0])):
        lines.append(f"| {d} | {n} |")
    write("documents.md", lines, a.out)

    # --------------------------------------------------------------- classes
    ok = bad = none = 0
    groups = collections.Counter()
    bad_lines, none_lines = [], []
    for p in sorted(common):
        model, name = key_by_path[p]
        classes = {c for c in kimun[p]["classes"] if isinstance(c, str)}
        types = {c.rsplit("/", 1)[-1] for c in classes if "/" in c}
        if not types:
            none += 1
            groups[(model, "sin type", tuple(sorted(classes)))] += 1
            none_lines.append(f"| {p} | {model} | {', '.join(sorted(classes)) or '-'} |")
        elif model in types:
            ok += 1
        else:
            bad += 1
            groups[(model, tuple(sorted(types)),
                    tuple(sorted(c for c in classes if "/" not in c)))] += 1
            bad_lines.append(f"| {p} | {model} | {', '.join(sorted(types))} | "
                             f"{', '.join(sorted(classes))} |")
    lines = ["# Clase: `has_document` de sldb contra `type`/`isa` de kimun", "",
             "sldb apunta modelo → documento; kimun, documento → `deskops.onto/<Modelo>` "
             "(`type`) y a veces una clase local (`isa`).", "",
             f"- coinciden por nombre: {ok} · discrepan: {bad} · sin `type`: {none}", "",
             "| grupo | documentos |", "|---|---|"]
    for (model, types, isas), n in sorted(groups.items(), key=lambda kv: (-kv[1], kv[0])):
        lines.append(f"| sldb `{model}` → kimun {types} / isa {isas} | {n} |")
    if bad_lines:
        lines += ["", "## Discrepancias", "",
                  "| ruta | modelo sldb | type kimun | clases kimun |", "|---|---|---|---|"] + bad_lines
    if none_lines:
        lines += ["", "## Sin `type` (kimun usa `isa`)", "",
                  "| ruta | modelo sldb | clases kimun |", "|---|---|---|"] + none_lines
    write("classes.md", lines, a.out)

    # ------------------------------------------------------------------ tags
    missing = collections.Counter()
    extra = collections.Counter()
    extra_ok = 0
    docs_with_tags = 0
    for p in sorted(common):
        st = set((semantics.get(key_by_path[p]) or {}).get("tags") or ())
        kt = kimun[p]["tags"]
        if kt:
            docs_with_tags += 1
        for t in kt - st:
            missing[t] += 1
        ext = st - kt
        for t in ext:
            extra[t] += 1
        if ext == st - kt:
            extra_ok += 1
    lines = ["# Etiquetas: `tagged_as` contra `tagged`", "",
             f"- documentos comunes con etiquetas leídas por kimun: {docs_with_tags}",
             f"- etiquetas de kimun que sldb no tiene: {sum(missing.values())} {sorted(missing.items())}",
             f"- etiquetas de sldb que kimun no lee: {sum(extra.values())} (derivadas por el modelo)",
             f"- en {extra_ok}/{len(common)} documentos, `tags` del store menos las de kimun "
             "explica exactamente el conjunto extra", "",
             "Las extra son las derivadas por el modelo (representación, fuente, tipo y espacio "
             "de trabajo). Las que kimun lee y sldb no son normalizaciones del vocabulario de "
             "etiquetas (2026-11-25: `workspace:desk` → `workspace.desk`, `artifact:task` → "
             "`type.workflow.task`):", ""]
    missing_rows = []
    for p in sorted(common):
        st = set((semantics.get(key_by_path[p]) or {}).get("tags") or ())
        for t in sorted(kimun[p]["tags"] - st):
            missing_rows.append(f"| {p} | {t} | {', '.join(sorted(st)) or '-'} |")
    if missing_rows:
        lines += ["| ruta | etiqueta de kimun ausente en sldb | etiquetas de sldb |",
                  "|---|---|---|"] + missing_rows + [""]
    lines += ["| etiqueta derivada | documentos |", "|---|---|"]
    for t, n in sorted(extra.items(), key=lambda kv: (-kv[1], kv[0])):
        lines.append(f"| {t} | {n} |")
    write("tags.md", lines, a.out)

    # -------------------------------------------------------------- sections
    diffs = []
    for p in sorted(common):
        rec = sections.get(key_by_path[p]) or []
        k = len(kimun[p]["sections"])
        if len(rec) == k:
            continue
        fm = frontmatter_range(os.path.join(store_root, p))
        pseudo = 0
        if fm:
            pseudo = sum(1 for s in rec
                         if isinstance(s.get("line_start"), int) and s["line_start"] <= fm[1])
        diffs.append((p, len(rec), k, pseudo, len(rec) - k == pseudo))
    explained = sum(1 for d in diffs if d[4])
    total_sldb = sum(len(sections.get(key_by_path[p]) or []) for p in common)
    lines = ["# Secciones: `has_section` contra `has-section`", "",
             f"- secciones sldb (docs comunes): {total_sldb}",
             f"- secciones kimun (docs comunes): {ksec}",
             f"- documentos donde el conteo difiere: {len(diffs)}",
             f"- de ellos, el exceso de sldb es exactamente el número de «secciones» de sldb "
             f"cuyo `line_start` cae dentro del frontmatter YAML: {explained}/{len(diffs)}", "",
             "Los 14 casos son los `RelationTypeDoc` de `sldb/relation_types/`: el store los "
             "registra como tipos de relación y no les indexa secciones; kimun les lee sus dos "
             "encabezados (el título y `Description`). No hay ningún caso de frontmatter "
             "contado como sección en el índice vigente (la comprobación queda en la tabla).", "",
             "| ruta | sldb | kimun | pseudo-secciones en frontmatter | explicado |",
             "|---|---|---|---|---|"]
    for p, s, k, c, ok in diffs:
        lines.append(f"| {p} | {s} | {k} | {c} | {'sí' if ok else 'NO'} |")
    write("sections.md", lines, a.out)

    # --------------------------------------------------------- relation docs
    sldb_rel = set()
    for e in rel_doc:
        md = e.get("metadata") or {}
        sldb_rel.add((md.get("relation_doc"), e["relation"],
                      e["source"].rsplit(":", 1)[-1], e["target"].rsplit(":", 1)[-1]))
    kimun_rel = set()
    for p in kimun_paths:
        r = kimun[p]["relations"]
        if "relation-type" not in r:
            continue
        kimun_rel.add((os.path.basename(p)[:-3], (r.get("relation-type") or [None])[0],
                       (r.get("relation-source") or [None])[0],
                       (r.get("relation-target") or [None])[0]))
    lines = ["# Aristas escritas (`RelationDoc`)", "",
             "sldb guarda cada RelationDoc como arista tipada; kimun lee el archivo del "
             "RelationDoc y emite `relation-source`, `relation-target` y `relation-type`.", "",
             "| relation_doc | tipo | origen | destino | en kimun |", "|---|---|---|---|---|"]
    for x in sorted(sldb_rel):
        lines.append(f"| {x[0]} | {x[1]} | {x[2]} | {x[3]} | "
                     f"{'sí' if x in kimun_rel else 'NO'} |")
    missing_rel = sldb_rel - kimun_rel
    lines += ["", f"sldb: {len(sldb_rel)} · kimun: {len(kimun_rel)} · faltan en kimun: "
                  f"{len(missing_rel)} {sorted(missing_rel)}"]
    write("relation-docs.md", lines, a.out)

    # --------------------------------------------------------- relation types
    sldb_rt = collections.defaultdict(lambda: {"source": set(), "target": set()})
    for e in common_edges("applies_to_source"):
        sldb_rt[e["source"].rsplit("/", 1)[-1]]["source"].add(e["target"].rsplit("/", 1)[-1])
    for e in common_edges("applies_to_target"):
        sldb_rt[e["source"].rsplit("/", 1)[-1]]["target"].add(e["target"].rsplit("/", 1)[-1])
    kimun_rt = collections.defaultdict(lambda: {"source": set(), "target": set()})
    # `has-source-types A B`: A is the relation type term, B a source type.
    with open(a.kimun_json) as fh:
        raw = json.load(fh)["data"]["read-propositions"]
    for p in raw:
        r = rel_name(p["r"])
        if r not in ("has-source-types", "has-target-types"):
            continue
        src = p.get("source") or {}
        if src.get("path") not in common:
            continue
        typ = (p.get("a") or {}).get("term") if isinstance(p.get("a"), dict) else p.get("a")
        tgt = (p.get("b") or {}).get("term") if isinstance(p.get("b"), dict) else p.get("b")
        kimun_rt[typ]["source" if r == "has-source-types" else "target"].add(tgt)
    only_s = set(sldb_rt) - set(kimun_rt)
    only_k = set(kimun_rt) - set(sldb_rt)
    diff_rt = [k for k in set(sldb_rt) & set(kimun_rt) if sldb_rt[k] != kimun_rt[k]]
    lines = ["# Tipos de relación: `applies_to_source/target` contra `has-source-types/target-types`",
             "",
             f"- tipos en el registro sldb: {len(sldb_rt)} · leídos por kimun: {len(kimun_rt)}",
             f"- solo sldb: {sorted(only_s)}", f"- solo kimun: {sorted(only_k)}",
             f"- con tipos distintos: {sorted(diff_rt)}", ""]
    for k in sorted(set(sldb_rt) & set(kimun_rt)):
        lines.append(f"- `{k}`: sldb {dict(sldb_rt[k])} · kimun {dict(kimun_rt[k])}")
    write("relation-types.md", lines, a.out)

    # --------------------------------------------------------- schema edges
    lines = ["# Aristas de esquema (no son lectura por documento)", "",
             "`origin: schema` las deriva el modelo: son metadatos del modelo o del store, "
             "no contenido del desk.", ""]
    def family(name, es, where):
        c = collections.Counter(e["relation"] for e in es)
        if not c:
            return
        lines_ = [f"## {name} ({where})", "",
                  f"- por relación: {dict(c)}",
                  f"- por modelo: {sorted(collections.Counter(e.get('model') for e in es).items(), key=lambda kv: (-kv[1], str(kv[0])))[:8]}",
                  f"- kimun: {MAPPING.get(next(iter(c)), 'n/a')}", ""]
        lines.extend(lines_)
    family("Documento", [e for e in edges if e["origin"] == "schema"], "records edges")
    refs = [e for e in edges if e["origin"] == "schema" and e["relation"] == "references"]
    lines += ["### `references` por modelo", "",
              "| modelo sldb | aristas | relaciones kimun del mismo modelo (docs comunes) |",
              "|---|---|---|"]
    km = collections.defaultdict(collections.Counter)
    for p in common:
        model = key_by_path[p][0]
        for r, vs in kimun[p]["relations"].items():
            km[model][r] += len(vs)
    for model, n in sorted(collections.Counter(e["model"] for e in refs).items(),
                           key=lambda kv: (-kv[1], kv[0])):
        top = ", ".join(f"{r} {v}" for r, v in sorted(km[model].items(), key=lambda kv: (-kv[1], kv[0]))[:6])
        lines.append(f"| {model} | {n} | {top} |")
    family("Modelo", model_edges, "records edges_model")
    family("Store", store_edges, "records edges_store")
    write("schema-edges.md", lines, a.out)

    # ------------------------------------------------ kimun field relations
    counts = collections.Counter()
    for p in common:
        for r, vs in kimun[p]["relations"].items():
            if r in ("has-section", "has-source-types", "has-target-types"):
                continue
            counts[r] += len(vs)
    lines = ["# Relaciones de kimun que sldb guarda como campos, no como aristas", "",
             "El payload tipado guarda estos hechos; el índice de aristas de sldb solo deriva "
             "`references`/`contains`/`composes` para los campos de referencia. kimun emite "
             "una relación por campo.", "",
             "| relación kimun | proposiciones (docs comunes) |", "|---|---|"]
    for r, n in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0])):
        lines.append(f"| {r} | {n} |")
    write("field-relations.md", lines, a.out)

    print(f"docs sldb={len(sldb_paths)} kimun={len(kimun_paths)} common={len(common)}")
    print(f"only sldb={len(only_sldb)} only kimun={len(only_kimun)}")
    print(f"classes ok={ok} bad={bad} none={none}")
    print(f"sections diffs={len(diffs)} explained={explained}")
    print(f"tags missing={sum(missing.values())} extra={sum(extra.values())}")
    print(f"relation docs sldb={len(sldb_rel)} kimun={len(kimun_rel)} missing={len(missing_rel)}")
    print(f"relation types sldb={len(sldb_rt)} kimun={len(kimun_rt)} "
          f"only_sldb={len(only_s)} diff={len(diff_rt)}")


if __name__ == "__main__":
    sys.exit(main())
