import sys, re, json, pathlib, concurrent.futures as cf
from typesafe_sdk import TypeSafeClient, Choice, Noul

root = pathlib.Path(sys.argv[1]); out = pathlib.Path(sys.argv[2])
files = ["AGENTS.md","README.md","docs/faq.md","docs/operacion-agentes.md"] + \
        sorted(str(p.relative_to(root)) for p in (root/"docs/v2").glob("*.md"))

def sections(rel):
    txt = (root/rel).read_text()
    parts = re.split(r"(?m)^(?=#{1,2} )", txt)
    for i, p in enumerate(parts):
        p = p.strip()
        if len(p) < 200: continue
        head = p.splitlines()[0][:100]
        yield {"file": rel, "idx": i, "heading": head, "text": p[:6000]}

PROBES = {
 "store": "Does the section say kimun TODAY relies on a persistent on-disk object store (.kimun/objects or a file-level Merkle store) as part of how it works? (The store was retired on 2026-12-02.)",
 "src_layout": "Does the section say the Clojure code TODAY lives under src/kimun/... or under kimun.kernel.* / kimun.lib.* / kimun.face.* namespaces? (Today code is in components/<name>/ and bases/<name>/ with namespaces kimun.<name>.*.)",
 "parity": "Does the section say parity with sldb v1 is a current requirement for kimun? (Parity was suspended on 2026-11-15.)",
 "ops_monolith": "Does the section describe `ops` as one single component that contains sdk, plugins, detector, doctor, workspace and models? (Today these are separate components: workspace-io, runtime, detector, doctor, capabilities.)",
 "ring_meaning": "Does the section define 'rings' as the data/knowledge ring scheme 0 core, 1 grammar and ontologies, 2 derived engines, 3 projections, 4 faces?",
 "layer_meaning": "Does the section define the code layers as kernel < lib < ops < face, enforced by bb lint?",
 "specir_location": "Does the section say specIR is a separate product or repository that kimun only serves as consumer, rather than something mounted directly on kimun?",
 "polylith": "Does the section say the repository is organised as a Polylith workspace (components, bases, projects)?",
}
CRIT = {"asserts_as_current": "States it as how things work today",
        "past_or_planned": "Mentions it only as retired, historical, or planned",
        "denies": "Says it is NOT the case",
        "silent": "The section does not address it"}

def probe_qs():
    return {k: Choice(instructions=v, criteria=CRIT) for k, v in PROBES.items()}

def doc_qs():
    return {
     "status": Choice(instructions="From the opening of this document, what status does it declare for itself?",
        criteria={"current_authority":"Declares itself authoritative or the current reference",
                  "draft":"Declares itself a draft or proposal",
                  "historical":"Declares itself historical, superseded or archived",
                  "undeclared":"Declares no status at all"}),
     "purpose_clear": Noul(instructions="Does the opening tell a newcomer in a few lines what this document is for and when to read it?"),
     "dated": Noul(instructions="Does the opening give a date or version for the content it describes?"),
    }

client = TypeSafeClient()
def ask(state, qs):
    r = client.system_one(model="jev-latest", state=state, questions=qs)
    return r.answers

def do_section(s):
    a = ask({"file": s["file"], "heading": s["heading"], "text": s["text"]}, probe_qs())
    return {**{k: s[k] for k in ("file","idx","heading")},
            "probes": {k: {"choice": v.choice, "conf": round(v.confidence,2)} for k, v in a.items()}}

def do_doc(rel):
    txt = (root/rel).read_text()[:2500]
    a = ask({"file": rel, "opening": txt}, doc_qs())
    return {"file": rel, "size": (root/rel).stat().st_size,
            "status": a["status"].choice, "status_conf": round(a["status"].confidence,2),
            "purpose_clear": round(a["purpose_clear"].noul,2), "dated": round(a["dated"].noul,2)}

secs = [s for f in files for s in sections(f)]
print(len(secs), "sections", file=sys.stderr)
with cf.ThreadPoolExecutor(8) as ex:
    docs = list(ex.map(do_doc, files))
    json.dump(docs, open(out/"docs.json","w"), indent=1, ensure_ascii=False)
    res = list(ex.map(do_section, secs))
    json.dump(res, open(out/"sections.json","w"), indent=1, ensure_ascii=False)
print("done", file=sys.stderr)
