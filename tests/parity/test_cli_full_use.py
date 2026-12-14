"""Full use of the kimun CLI, as a user would: `bin/kimun` in a subprocess, on a small git repo built
here (never the project's own declarations), with `HOME` pointed at a temporary directory.

This is the retirement criterion of SLDB (stage E0 of the sldb -> kimun migration): sldb's
`tests/cli/test_cli_full_use.py` passes against kimun for every operation that still makes sense.
Each test states the same property as its sldb twin, not a sample of output:

- text: `text_extract` after `text_render` gives back the data;
- writes: after every write the project is whole (`kimun doctor` finds no error) and a read
  returns what was written;
- an edit made outside kimun is seen at once: the file is the source, there is nothing to absorb;
- track/untrack keep the file; move follows the file; reads name the document; edges are valid;
- models are declared, registered, extended and grown; predicates round-trip; generated
  documents are written once;
- every leaf command of kimun's CLI answers `--help`.

Operations are named by their canonical name in sldb's `docs/architecture/command-taxonomy.md`.
`OPS` is the only place that knows how kimun spells each one; `NO_LONGER_MEANINGFUL` holds the
operations that only existed because of sldb's design, each with the reason and the document that
records it. A spelling is an argv prefix; `$0`, `$1`… in it are replaced by the arguments, written
as EDN (`edn`), and otherwise the arguments are appended.

Environment: `KIMUN_TEST_PREFIX` (shell words) is put before every call, e.g. a lock and a memory
cap; `KIMUN_SEMANTIC_PYTHON` reaches `kimun doctor` and `kimun sparql` (SHACL and SPARQL run in the
semantic adapter).
"""

from __future__ import annotations

import json
import os
import re
import shlex
import shutil
import subprocess
from pathlib import Path

import pytest
import yaml

ROOT = Path(__file__).resolve().parents[2]
KIMUN = ROOT / "bin" / "kimun"
SLDB_TEST = Path.home() / "proyectos/SLDB_1/sldb/tests/cli/test_cli_full_use.py"
TAXONOMY_VS_KIMUN = Path.home() / "proyectos/SLDB_1/sala/2026-12-02-migracion-kimun/taxonomia-vs-kimun.md"
DECL = "kimun/guide.clj"
MODEL = "GuideDoc"
CLASS = "guide.model/Guide"
DOC = "docs/guia.md"

#: The canonical operations of sldb's OPS table (its full-use test), in its order.
CANONICAL = (
    "text_render", "text_extract", "text_roundtrip_check", "stores_init", "stores_check", "stores_update",
    "stores_rebuild_index", "models_register", "models_read", "models_reindex", "models_create",
    "models_fields_add", "models_validate", "documents_update", "tags_equivalent_add", "predicates_create",
    "predicates_list", "predicates_read", "predicates_delete", "predicates_export", "predicates_sync",
    "predicates_validate", "selfdoc_sync", "documents_create", "documents_list", "documents_select",
    "documents_track", "documents_untrack", "documents_delete", "documents_replace_text", "documents_move",
    "documents_ast", "documents_history", "fields_read", "fields_set", "fields_remove", "fields_list_edit",
    "sections_read", "search", "relation_types_init", "edges_rebuild", "edges_check", "edges_read",
)

#: Canonical operation -> how kimun spells it.
OPS: dict[str, tuple[str, ...]] = {
    "text_render": ("render", MODEL),
    "text_extract": ("extract", MODEL),
    "text_roundtrip_check": ("validate", MODEL, "--mode", "strict-roundtrip"),
    # a model is a class, a SHACL shape and a (def-projection …): declared forms, checked on write
    "models_create": ("declare", "add", "--to", DECL),
    # registering is binding files to the class: (isa (files GLOB) Class)
    "models_register": ("declare", "add", "--to", DECL),
    "models_read": ("eval", "(projection-rules $0)"),
    # growing a model is editing its declaration; write-file! refuses a set that no longer reads
    "models_fields_add": ("eval", "(let [d (decompose-doc $0)] (write-file! $0 (clojure.string/replace-first "
                                  "(:content d) $1 $2) {:expected-hash (:content-hash d)}))"),
    "models_validate": ("declare", "read", "--declared-only"),
    "documents_create": ("eval", "(write-projection! $0 $1 {:projection $2})"),
    "documents_update": ("eval", "(write-projection! $0 $1)"),
    "documents_track": ("declare", "add", "--to", DECL),
    # an untrack is an append-only retraction of the (isa …) that binds the file
    "documents_untrack": ("declare", "add", "--to", DECL),
    "documents_list": ("eval", "(projection-report)"),
    "documents_select": ("eval", "(projection-report $0)"),
    "documents_replace_text": ("eval", "(let [d (decompose-doc $0)] (write-file! $0 (clojure.string/replace-first "
                                       "(:content d) $1 $2) {:expected-hash (:content-hash d)}))"),
    # `git mv` moves the file; reanchor! joins the node to its new anchor, with a reason
    "documents_move": ("eval", "(reanchor! {:node $0 :old $1 :at $2 :reason $3})"),
    "documents_ast": ("types", "compact"),
    "fields_read": ("fields", "get"),
    "fields_set": ("fields", "set"),
    "fields_list_edit": ("fields", "set"),
    "fields_remove": ("eval", "(fields-remove! $0 $1)"),
    "sections_read": ("eval", "(decompose-doc $0)"),
    "search": ("sparql",),
    "edges_read": ("eval", "(view-data {:focus $0 :depth 1 :direction :both})"),
    # equivalence is a declared SKOS proposition (principle 1: identity is declared)
    "tags_equivalent_add": ("declare", "add", "--to", DECL),
    "predicates_create": ("declare", "add", "--to", DECL),
    "predicates_list": ("eval", "(relations)"),
    "predicates_read": ("eval", "(resolve-ref $0)"),
    "predicates_delete": ("declare", "add", "--to", DECL),
    "predicates_export": ("eval", "(export-rdf {:contexts [$0]})"),
    "predicates_validate": ("declare", "read", "--declared-only"),
    "selfdoc_sync": ("declare", "generate"),
}

_TAX = "SLDB_1 sala/2026-12-02-migracion-kimun/taxonomia-vs-kimun.md"

#: Canonical operation -> (why it stops making sense in kimun, the document that records it).
NO_LONGER_MEANINGFUL: dict[str, tuple[str, str]] = {
    "stores_init": ("there is no store: a kimun/*.clj declaration file is enough", _TAX),
    "stores_check": ("integrity of sldb's catalog and objects; the health that still makes sense is "
                     "`stores health` / `doctor`, used here as 'the project is whole'", _TAX),
    "stores_update": ("derived indexes; documents are sources and are read where they are", _TAX),
    "stores_rebuild_index": ("derived indexes", _TAX),
    "models_reindex": ("derived index; the session is rebuilt with reload!", _TAX),
    "predicates_sync": ("there is no separate registry: the declared relation is the source", _TAX),
    "documents_delete": ("the document is a source outside kimun: `git rm`, and kimun sees the anchor :missing", _TAX),
    "documents_history": ("git is the history (`git log -- path`, `stores changed --since`)", _TAX),
    "relation_types_init": ("base relations come from a context or a vocab.* package", _TAX),
    "edges_rebuild": ("derived edge index; reload!", _TAX),
    "edges_check": ("there is no persisted index that can drift from the documents", _TAX),
}

RETRACTION_QUESTION = (
    "JP: ¿cómo se lee una retractación en kimun? `diagram-amend-form :retract` (lib/declare/amend.cljc) "
    "emite `(retract prop:ID \"motivo\")`, pero el lector de declaraciones no conoce `retract` "
    "(declare/unresolved) y el ligado de archivos (`linked-files`) no mira `:replaces`. ¿La retractación es "
    "una forma propia del Anillo 1 que deja la proposición dicha con el hecho encima y la saca de lo vigente "
    "(ligado de archivos, relaciones, consultas), o se escribe como una proposición con `:replaces`, y en ese "
    "caso cuál?"
)

GUIDE_DECL = '''(ns guide.model
  "Guide model for the CLI full-use parity test."
  {:iri "urn:kimun:test:guide:" :how :declared :by "test"}
  (:require [vocab.rdf :as rdf]
            [vocab.rdfs :as rdfs]
            [vocab.dcterms :as dcterms]
            [vocab.skos :as skos]
            [vocab.sh :as sh]))

(relation isa "Binds a file to a class." {:kind :object})
(relation status "Status of the guide." {:kind :datatype})
(relation owner "Who keeps the guide." {:kind :datatype})
(relation intro "Opening paragraph." {:kind :datatype})
(relation benefits "Why it helps." {:kind :datatype})

(rdf/type guide.model/Guide rdfs/Class)

(sh/NodeShape guide.model/GuideShape
  {sh/targetClass guide.model/Guide
   sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string sh/pattern "\\\\S"}
                {sh/path guide.model/status sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path guide.model/owner sh/maxCount 1 sh/datatype xsd/string}
                {sh/path guide.model/intro sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}
                {sh/path guide.model/benefits sh/minCount 1 sh/datatype xsd/string}]})

(def-projection GuideDoc
  "A guide: frontmatter, a title, an intro and a list of benefits."
  {:class guide.model/Guide
   :shape guide.model/GuideShape
   :template "---\\nstatus: ⸢rev•status⸥\\nowner: ⸢optrev•owner⸥\\n---\\n\\n# ⸢rev•title⸥\\n\\n⸢rev•intro⸥\\n\\n## Benefits\\n\\n- ⸢rev,list•benefits⸥\\n"
   :fields {dcterms/title {:key "title" :placement :title}
            guide.model/status {:key "status" :placement :frontmatter}
            guide.model/owner {:key "owner" :placement :frontmatter}
            guide.model/intro {:key "intro" :placement :section}
            guide.model/benefits {:key "benefits" :placement :section :title "Benefits"}}})
'''

GUIDE_DATA = {
    "title": "Guía de ejemplo",
    "status": "draft",
    "owner": "jp",
    "intro": "Un documento que es fuente legible y contrato a la vez.",
    "benefits": ["Fuente legible.", "Datos tipados."],
}


# --- driving the CLI ---------------------------------------------------------------------------

def edn(v) -> str:
    """`v` written as EDN: strings, numbers, booleans, None, lists and dicts (string keys)."""
    if isinstance(v, bool):
        return "true" if v else "false"
    if v is None:
        return "nil"
    if isinstance(v, (int, float)):
        return repr(v)
    if isinstance(v, str):
        return json.dumps(v, ensure_ascii=False)
    if isinstance(v, (list, tuple)):
        return "[" + " ".join(edn(x) for x in v) + "]"
    if isinstance(v, dict):
        return "{" + " ".join(f"{edn(k)} {edn(x)}" for k, x in v.items()) + "}"
    raise TypeError(f"no EDN for {v!r}")


def kimun(cwd: Path, *argv: str, ok: bool = True) -> subprocess.CompletedProcess:
    """`bin/kimun ARGV` in `cwd` with HOME beside it; with `ok`, fail on a non-zero exit."""
    env = {**os.environ, "HOME": str(cwd.parent / "home"), "USER": "tester"}
    prefix = shlex.split(os.environ.get("KIMUN_TEST_PREFIX", ""))
    done = subprocess.run([*prefix, str(KIMUN), *argv], cwd=cwd, env=env, capture_output=True, text=True,
                          timeout=3600)
    if ok:
        assert done.returncode == 0, f"kimun {' '.join(argv)} -> {done.returncode}\n{done.stdout}\n{done.stderr}"
    return done


def spelling(name: str, args: tuple) -> list[str]:
    """The argv of operation `name` with `args`: substituted into `$i` (as EDN) or appended."""
    spelled = OPS[name]
    if not any(re.search(r"\$\d", t) for t in spelled):
        return [*spelled, *args]
    return [re.sub(r"\$(\d)", lambda m: edn(args[int(m.group(1))]), t) for t in spelled]


def op(cwd: Path, name: str, *args, ok: bool = True) -> subprocess.CompletedProcess:
    """Run operation `name` through kimun's CLI in `cwd` (JSON envelope on stdout)."""
    return kimun(cwd, *spelling(name, args), ok=ok)


def op_data(cwd: Path, name: str, *args):
    """The `data` of the envelope of `name` (for `eval`, the value of the expression)."""
    data = json.loads(op(cwd, name, *args).stdout)["data"]
    return data["value"] if OPS[name][0] == "eval" else data


def envelope(done: subprocess.CompletedProcess) -> dict:
    return json.loads(done.stdout)


def field(cwd: Path, name: str, doc: str = DOC):
    return op_data(cwd, "fields_read", doc, name)["value"]


def project_is_whole(cwd: Path) -> bool:
    """sldb's 'the store is whole': kimun doctor finds no error (repairable is not an error)."""
    return envelope(kimun(cwd, "doctor", ok=False))["ok"] is True


def listed(cwd: Path) -> list[str]:
    return [r["path"] for r in op_data(cwd, "documents_list")["roundtrips"]]


def declared(cwd: Path, name: str, form: str) -> dict:
    """`declare add` of `form` through operation `name`: the data of its answer."""
    return op_data(cwd, name, form)


def git(cwd: Path, *args: str) -> str:
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout


# --- fixtures ----------------------------------------------------------------------------------

@pytest.fixture(scope="session")
def template(tmp_path_factory) -> Path:
    """A git repo with the guide model declared and one document created and tracked: built once."""
    base = tmp_path_factory.mktemp("kimun-cli")
    repo = base / "repo"
    (repo / "kimun").mkdir(parents=True)
    (base / "home").mkdir()
    git(repo, "init", "-q")
    git(repo, "config", "user.email", "t@t")
    git(repo, "config", "user.name", "t")
    (repo / DECL).write_text(GUIDE_DECL, encoding="utf-8")
    (repo / "guide.data.yaml").write_text(yaml.safe_dump(GUIDE_DATA, allow_unicode=True), encoding="utf-8")
    op(repo, "documents_create", DOC, GUIDE_DATA, MODEL)
    declared(repo, "documents_track", f'(isa (at "{DOC}") {CLASS})')
    git(repo, "add", "-A")
    git(repo, "commit", "-qm", "base")
    return repo


@pytest.fixture
def repo(template, tmp_path) -> Path:
    """A private copy of the template, so each test may write."""
    copy = tmp_path / "repo"
    shutil.copytree(template, copy, symlinks=True)
    (tmp_path / "home").mkdir()
    return copy


# --- the table itself --------------------------------------------------------------------------

def test_every_canonical_operation_is_spelled_or_no_longer_meaningful():
    assert set(OPS) & set(NO_LONGER_MEANINGFUL) == set()
    assert sorted(set(OPS) | set(NO_LONGER_MEANINGFUL)) == sorted(CANONICAL)
    if SLDB_TEST.is_file():
        block = SLDB_TEST.read_text(encoding="utf-8").split("OPS: dict")[1].split("\n}\n")[0]
        assert sorted(re.findall(r'^\s+"([a-z_]+)":', block, re.M)) == sorted(CANONICAL)


def test_every_no_longer_meaningful_operation_is_recorded_so():
    """Not invented here: the record says SIN SENTIDO for each one (checked when the record is reachable)."""
    for name, (reason, doc) in NO_LONGER_MEANINGFUL.items():
        assert reason and doc == _TAX
    if TAXONOMY_VS_KIMUN.is_file():
        text = TAXONOMY_VS_KIMUN.read_text(encoding="utf-8")
        for name in NO_LONGER_MEANINGFUL:
            assert re.search(rf"^\| {name}\b[^|]*\|[^|]*\| SIN SENTIDO \|", text, re.M), name


# --- the properties ----------------------------------------------------------------------------

def test_the_template_project_is_whole(repo):
    assert project_is_whole(repo)
    assert listed(repo) == [DOC]


def test_extract_after_render_gives_back_the_data(repo):
    op(repo, "text_render", "--data", "guide.data.yaml", "-o", "out.md")
    op(repo, "text_extract", "--input", "out.md", "-o", "out.yaml")
    assert yaml.safe_load((repo / "out.yaml").read_text()) == GUIDE_DATA
    assert op_data(repo, "text_roundtrip_check", "--input", DOC)["ok"] is True


@pytest.mark.parametrize("write, args, read, expected", [
    ("fields_set", (DOC, "title", '"Otro título"'), "title", "Otro título"),
    ("fields_list_edit", (DOC, "benefits", json.dumps([*GUIDE_DATA["benefits"], "Uno más"])), "benefits", "Uno más"),
    ("documents_replace_text", (DOC, "fuente legible", "fuente amable"), "intro", "fuente amable"),
])
def test_a_write_is_read_back_and_leaves_the_project_whole(repo, write, args, read, expected):
    op(repo, write, *args)
    assert expected in field(repo, read)
    assert project_is_whole(repo)


def test_track_binds_the_file_to_its_model_and_keeps_the_payload(repo):
    (repo / "docs/otra.md").write_text((repo / DOC).read_text().replace("Guía de ejemplo", "Otra"))
    assert op(repo, "fields_read", "docs/otra.md", "title", ok=False).returncode != 0
    declared(repo, "documents_track", f'(isa (at "docs/otra.md") {CLASS})')
    assert field(repo, "title", "docs/otra.md") == "Otra"
    assert sorted(listed(repo)) == ["docs/guia.md", "docs/otra.md"]
    assert project_is_whole(repo)


@pytest.mark.xfail(strict=True, reason=RETRACTION_QUESTION)
def test_untrack_then_track_keeps_the_file_and_the_payload(repo):
    before = field(repo, "title")
    isa = op_data(repo, "documents_track", f'(isa (at "{DOC}") {CLASS})')  # already there: not added
    assert isa["added"] is False
    about = envelope(kimun(repo, "declare", "about", "--path", DOC))["data"]["results"]
    prop = next(r["proposition"]["id"] for r in about if r["proposition"]["r"] == "guide.model/isa")
    declared(repo, "documents_untrack", f'(retract prop:{prop} "untrack")')
    assert (repo / DOC).is_file()
    assert listed(repo) == []
    declared(repo, "documents_track", f'^{{:reason "track again"}} (isa (at "{DOC}") {CLASS})')
    assert field(repo, "title") == before
    assert project_is_whole(repo)


def test_an_edit_outside_kimun_is_seen_at_once(repo):
    path = repo / DOC
    path.write_text(path.read_text().replace("# Guía de ejemplo", "# Editada a mano"))
    changed = envelope(kimun(repo, "stores", "changed", "--since", "HEAD"))["data"]["files"]
    assert [f["path"] for f in changed] == [DOC]
    assert field(repo, "title") == "Editada a mano"
    assert project_is_whole(repo)


def test_refusing_a_write_leaves_file_and_project_as_they_were(repo):
    text = (repo / DOC).read_text()
    refused = op(repo, "fields_remove", DOC, ["benefits"], ok=False)
    assert refused.returncode != 0
    assert (repo / DOC).read_text() == text
    assert project_is_whole(repo)


def test_refusing_a_required_field_removal_says_why(repo):
    refused = envelope(op(repo, "fields_remove", DOC, ["benefits"], ok=False))
    assert refused["error"]["type"] == "projection/bad-value"
    assert "requires field `benefits`" in refused["error"]["message"]


def test_an_optional_field_is_removed_and_read_back_absent(repo):
    op(repo, "fields_remove", DOC, ["owner"])
    assert op(repo, "fields_read", DOC, "owner", ok=False).returncode != 0 or field(repo, "owner") in (None, "")
    assert field(repo, "title") == GUIDE_DATA["title"]
    assert project_is_whole(repo)


def test_move_keeps_the_project_whole_and_follows_the_file(repo):
    (repo / "docs/sub").mkdir()
    git(repo, "mv", DOC, "docs/sub/guia.md")
    op(repo, "documents_move", CLASS, f"at:{DOC}", "at:docs/sub/guia.md", "the guide moved")
    assert (repo / "docs/sub/guia.md").is_file() and not (repo / DOC).exists()
    assert listed(repo) == ["docs/sub/guia.md"]
    assert field(repo, "title", "docs/sub/guia.md") == GUIDE_DATA["title"]
    assert project_is_whole(repo)


def test_reads_name_the_document(repo):
    query = ('PREFIX dcterms: <http://purl.org/dc/terms/> '
             'SELECT ?doc WHERE { ?doc dcterms:title ?t FILTER regex(?t, "ejemplo") }')
    assert {"doc": f"at:{DOC}"} in op_data(repo, "search", query)["rows"]
    titles = [b.get("title") for b in op_data(repo, "sections_read", DOC)["blocks"] if b["kind"] == "heading"]
    assert titles == ["Guía de ejemplo", "Benefits"]
    assert op_data(repo, "models_read", MODEL)["projection"] == MODEL
    assert [r["path"] for r in op_data(repo, "documents_select", MODEL)["roundtrips"]] == [DOC]
    assert op_data(repo, "documents_ast", DOC)["files"][0]["nodes"]


def test_edges_are_valid(repo):
    edges = op_data(repo, "edges_read", f"at:{DOC}")["edges"]
    relations = op_data(repo, "predicates_list")
    assert any(e["relation"] == "vocab.dcterms/title" for e in edges)
    assert any(e["relation"] == "guide.model/isa" and e["target"] == CLASS for e in edges)
    assert all(e["relation"] in relations for e in edges)


HELP_ALL = r"""
(require '[kimun.face.cli.main :as main])
(def tables
  {"stores" 'kimun.face.cli.commands.stores/commands "declare" 'kimun.face.cli.commands.declare/commands
   "fields" 'kimun.face.cli.commands.fields/commands "include" 'kimun.face.cli.commands.include/commands
   "pkg" 'kimun.face.cli.commands.pkg/commands "vocab" 'kimun.face.cli.commands.vocab/commands
   "code" 'kimun.face.cli.commands.code/commands "serve" 'kimun.face.cli.commands.serve/commands})
(def leaves
  (sort (mapcat (fn [g] (if-let [t (tables g)] (map #(vector g %) (keys @(resolve t))) [[g]]))
                (keys main/groups))))
(def bad
  (remove (fn [leaf]
            (let [{:keys [envelope]} (main/run (conj (vec leaf) "--help") {"USER" "t"} ".")]
              (and (:ok envelope) (re-find (re-pattern (str "(?m)^\\s+.*\\b" (first leaf) "\\b")) (get-in envelope [:data :usage])))))
          leaves))
(println (count leaves))
(binding [*out* *err*] (doseq [b bad] (println b)))
"""


def test_every_leaf_command_of_the_cli_answers_help(tmp_path):
    """Every group and subcommand kimun's CLI routes answers `--help` with the usage that names its group."""
    (tmp_path / "home").mkdir()
    env = {**os.environ, "HOME": str(tmp_path / "home")}
    prefix = shlex.split(os.environ.get("KIMUN_TEST_PREFIX", ""))
    done = subprocess.run([*prefix, "bb", "--config", str(ROOT / "bb.edn"), "-e", HELP_ALL], cwd=tmp_path, env=env,
                          capture_output=True, text=True, timeout=3600)
    assert done.returncode == 0, done.stderr
    assert int(done.stdout.split()[-1]) >= 40
    assert done.stderr.strip() == ""


# --- models, documents, tags, predicates, generated documents ----------------------------------

NOTA_FORMS = (
    '(relation body "Body of a note." {:kind :datatype})',
    "(rdf/type guide.model/Nota rdfs/Class)",
    "(sh/NodeShape guide.model/NotaShape {sh/targetClass guide.model/Nota "
    "sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string} "
    "{sh/path guide.model/body sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string}]})",
    '(def-projection NotaDoc "A note." {:class guide.model/Nota :shape guide.model/NotaShape '
    ':template "# ⸢rev•title⸥\\n\\n⸢rev•body⸥\\n" '
    ':fields {dcterms/title {:key "title" :placement :title} guide.model/body {:key "body" :placement :section}}})',
)


def _nota(repo: Path) -> None:
    for form in NOTA_FORMS:
        assert declared(repo, "models_create", form)["added"] is True


def test_a_created_model_registers_once_and_takes_documents(repo):
    _nota(repo)
    register = '(isa (files "notas/*.md") guide.model/Nota)'
    assert declared(repo, "models_register", register)["added"] is True
    assert declared(repo, "models_register", register)["added"] is False
    op(repo, "documents_create", "notas/una.md", {"title": "Una", "body": "Texto."}, "NotaDoc")
    assert field(repo, "title", "notas/una.md") == "Una"
    assert project_is_whole(repo)


def test_documents_update_is_read_back(repo):
    data = {**GUIDE_DATA, "title": "Nuevo"}
    assert op_data(repo, "documents_update", DOC, data)["projection"] == MODEL
    assert field(repo, "title") == "Nuevo"
    assert project_is_whole(repo)


def test_an_equivalence_is_declared_once_and_known_from_both_sides(repo):
    assert declared(repo, "tags_equivalent_add", "(skos/exactMatch local.c global.d)")["added"] is True
    assert declared(repo, "tags_equivalent_add", "(skos/exactMatch local.c global.d)")["added"] is False
    about = envelope(kimun(repo, "declare", "about", "global.d"))["data"]["results"]
    assert any(r["proposition"]["r"] == "vocab.skos/exactMatch" and r["other"] == {"term": "local.c"} for r in about)


def test_predicates_round_trip(repo):
    form = '(relation depende "A depends on B." {:kind :object})'
    assert declared(repo, "predicates_create", form)["relations"] == ["depende"]
    assert declared(repo, "predicates_create", form)["added"] is False
    read = op_data(repo, "predicates_read", "rel:guide.model/depende")
    assert (read["kind"], read["exists"]) == ("relation", True)
    assert op_data(repo, "predicates_list")["guide.model/depende"]["doc"] == "A depends on B."
    turtle = op_data(repo, "predicates_export", "guide.model")["text"]
    assert re.search(r"model:depende\s+rdf:type rdf:Property", turtle)
    assert "A depends on B." in turtle
    op(repo, "predicates_validate")


@pytest.mark.xfail(strict=True, reason=RETRACTION_QUESTION)
def test_a_deleted_predicate_is_no_longer_listed(repo):
    declared(repo, "predicates_create", '(relation depende "A depends on B." {:kind :object})')
    declared(repo, "predicates_delete", '(retract rel:guide.model/depende "no longer used")')
    assert "guide.model/depende" not in op_data(repo, "predicates_list")


GENERATED = ('(generated "knowledge/relations.md" (fn [_] (str "# Relations\\n\\n" '
             '(apply str (map #(str "- " % "\\n") (sort (keys (relations))))))))')


def test_generated_documents_are_written_once(repo):
    declared(repo, "models_create", GENERATED)
    first = op_data(repo, "selfdoc_sync")
    assert first["summary"] == {"files": 1, "created": 1}
    assert "- benefits" in (repo / "knowledge/relations.md").read_text()
    assert op_data(repo, "selfdoc_sync")["summary"] == {"files": 1, "unchanged": 1}
    assert kimun(repo, "declare", "generate", "--check").returncode == 0
    assert project_is_whole(repo)


def test_a_created_model_takes_optional_numbers_enums_and_a_family(repo):
    forms = (
        '(relation score "Score." {:kind :datatype})',
        '(relation kind "Kind (SKOS concept)." {:kind :object})',
        "(rdf/type guide.model/Puntaje rdfs/Class)",
        "(rdfs/subClassOf guide.model/Puntaje guide.model/Notas)",
        "(rdf/type guide.model/kind-a skos/Concept)",
        '(skos/prefLabel guide.model/kind-a "a")',
        "(rdf/type guide.model/kind-b skos/Concept)",
        '(skos/prefLabel guide.model/kind-b "b")',
        "(sh/NodeShape guide.model/PuntajeShape {sh/targetClass guide.model/Puntaje "
        "sh/property [{sh/path dcterms/title sh/minCount 1 sh/maxCount 1 sh/datatype xsd/string} "
        "{sh/path guide.model/score sh/maxCount 1 sh/datatype xsd/decimal} "
        "{sh/path guide.model/kind sh/maxCount 1 sh/in [guide.model/kind-a guide.model/kind-b]}]})",
        '(def-projection PuntajeDoc "A scored note." {:class guide.model/Puntaje :shape guide.model/PuntajeShape '
        ':template "---\\nscore: ⸢optrev•score⸥\\nkind: ⸢optrev•kind⸥\\n---\\n\\n# ⸢rev•title⸥\\n" '
        ':fields {dcterms/title {:key "title" :placement :title} guide.model/score {:key "score" :placement :frontmatter} '
        'guide.model/kind {:key "kind" :placement :frontmatter}}})',
        '(isa (files "puntajes/*.md") guide.model/Puntaje)',
    )
    for form in forms:
        assert declared(repo, "models_create", form)["added"] is True
    op(repo, "documents_create", "puntajes/una.md", {"title": "Una", "score": 2.5, "kind": "b"}, "PuntajeDoc")
    assert field(repo, "score", "puntajes/una.md") == 2.5
    assert field(repo, "kind", "puntajes/una.md") == "b"
    refused = op(repo, "documents_create", "puntajes/mala.md", {"title": "Mala", "kind": "z"}, "PuntajeDoc", ok=False)
    assert refused.returncode != 0 and not (repo / "puntajes/mala.md").exists()
    family = envelope(kimun(repo, "declare", "about", "guide.model/Notas", "--exact"))["data"]["results"]
    assert any(r["proposition"]["r"] == "vocab.rdfs/subClassOf" for r in family)
    assert project_is_whole(repo)


def test_a_created_model_extends_a_registered_base(repo):
    _nota(repo)
    declared(repo, "models_register", '(isa (files "notas/**/*.md") guide.model/Nota)')
    for form in (
        '(relation extra "Extra." {:kind :datatype})',
        "(rdfs/subClassOf guide.model/Hija guide.model/Nota)",
        "(sh/NodeShape guide.model/HijaShape {sh/targetClass guide.model/Hija "
        "sh/property [{sh/path guide.model/extra sh/maxCount 1 sh/datatype xsd/integer}]})",
        '(def-projection HijaDoc "A note with an extra." {:class guide.model/Hija :shape guide.model/HijaShape '
        ':template "# ⸢rev•title⸥\\n\\n⸢rev•body⸥\\n\\n## Extra\\n\\n⸢optrev•extra⸥\\n" '
        ':fields {dcterms/title {:key "title" :placement :title} guide.model/body {:key "body" :placement :section} '
        'guide.model/extra {:key "extra" :placement :section :title "Extra"}}})',
    ):
        assert declared(repo, "models_create", form)["added"] is True
    declared(repo, "models_register", '(isa (files "notas/hijas/*.md") guide.model/Hija)')
    op(repo, "documents_create", "notas/hijas/una.md", {"title": "Una", "body": "Texto.", "extra": 3}, "HijaDoc")
    read = op_data(repo, "fields_read", "notas/hijas/una.md", "extra")
    # `fields get` answers a section value as its text: typing it by the shape is left open
    assert (read["projection"], str(read["value"])) == ("HijaDoc", "3")
    assert project_is_whole(repo)


def test_growing_a_model_is_checked_and_documents_take_the_new_field(repo):
    grown = (
        ('(relation intro ', '(relation tag "A tag." {:kind :datatype})\n(relation intro '),
        ('{sh/path guide.model/owner sh/maxCount 1 sh/datatype xsd/string}',
         '{sh/path guide.model/owner sh/maxCount 1 sh/datatype xsd/string}\n'
         '                {sh/path guide.model/tag sh/maxCount 1 sh/datatype xsd/string}'),
        ('{:key "owner" :placement :frontmatter}',
         '{:key "owner" :placement :frontmatter}\n            guide.model/tag {:key "tag" :placement :frontmatter}'),
        ('owner: ⸢optrev•owner⸥\\n', 'owner: ⸢optrev•owner⸥\\ntag: ⸢optrev•tag⸥\\n'),
    )
    for old, new in grown:
        op(repo, "models_fields_add", DECL, old, new)
    op(repo, "models_validate")
    assert any(r["key"] == "tag" for r in op_data(repo, "models_read", MODEL)["rules"])
    op(repo, "fields_set", DOC, "tag", '"nuevo"')
    assert field(repo, "tag") == "nuevo"
    text = (repo / DECL).read_text()
    broken = op(repo, "models_fields_add", DECL, "(def-projection GuideDoc", "(def-projection GuideDoc (", ok=False)
    assert broken.returncode != 0 and (repo / DECL).read_text() == text
    assert project_is_whole(repo)
