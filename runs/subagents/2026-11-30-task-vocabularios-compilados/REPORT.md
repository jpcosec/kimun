# Task Report: Compilador de vocabularios Turtle y RDF-XML a contextos Clojure y los vocabularios compilados

**Task ID:** `task-compilador-de-vocabularios-turtle-y-rdf-xml-a-contextos-clojure-y-los-vocabularios-compilados`
**Branch / Worktree:** `feat/vocab-compile` (`/home/jp/proyectos/kimun-vocab`), fast-forward merged into `main`
**Date:** 2026-12-01

## 1. Baseline & R/A/B Measurement

- Before enabling R/A/B in the kernel (`kimun/*.clj`), only `kimun/architecture.clj` existed (`rab-before.txt`):
  - Declared relations: `in-ring`, `requires-ns` (2 relations)
  - Type bindings (`isa` via `type-of`): 5
  - Undeclared relation assertions: **0**
  - `:bad-object-kind` violations: **0**
- Existing architecture anchor certainty & identity preservation:
  - `anchors-before.json` (`kimun/architecture.clj`): `5` resolved anchors (`{"files": 1, "anchors": 5, "opened": 5, "by-status": {"resolved": 5}}`).
  - `anchors-after.json`: all 5 `kimun/architecture.clj` proposition IDs remain byte-identical, plus `36` resolved anchors in `kimun/vocab.clj` (`41` total resolved anchors).
  - `baseline-eval.json` -> `after-eval.json`: `KernelDocstring: "firm"`, `RingZeroNamespace: "firm"` unchanged; `(summary)` relations increased from `2` -> `3` (`compiled-from`), propositions `807` -> `841` (+18 `compiled-from` assertions + 16 observed source/docstring propositions).
- Existing test suites that previously omitted `:def-relation` before `:assert` were updated cleanly to declare their test relations (`db_test.cljc`, `datalog_test.cljc`, `hooks_test.cljc`, `datalevin_test.cljc`, `notation_test.cljc`, `spec_export_test.cljc`, `turtle_test.cljc` + `golden-session.trig`, `views_test.cljc`). Kernel built-in closing relations `action/accepted` and `action/dismissed` were registered alongside `isa` in `kimun.kernel.graph.db/builtin-relations`.

## 2. Implementation Summary

- **Python adapter & SemanticEngine (`adapters/semantic/kimun_semantic/ops.py`, `engine.cljc`, `process.cljc`):**
  - Added `triples` operation returning sorted RDF terms (`{"s": T, "p": T, "o": T}`) in N-Triples order for Turtle and RDF/XML.
  - Added RDF 1.1 `xsd:string` normalization in `ops.py` (`_norm_term`) so `"text"` and `"text"^^xsd:string` are isomorphic under `isomorphic_op`.
- **Kernel (`literal.cljc`, `types.cljc`, `ref.cljc`, `datalog.cljc`, `db.cljc`):**
  - Added `#iri "<IRI>"` (`{:term "<IRI>" :iri true}`, `:graph/bad-iri` on invalid IRIs) and `#typed ["lex" "<IRI>"]` (`{:literal :datatype}`, without XSD lexical check, permitting non-XSD absolute datatypes).
  - Added `:collection` vector node kind (`node-id` `"col:<pr-str>"`, Datalog indexing) and `relation-kinds` (`#{:object :datatype :annotation :property}`).
  - Enforced R/A/B in `apply-assert` (`:graph/undeclared-relation`, `:graph/bad-object-kind`).
  - Appended 3 new oracle fixtures to `test/fixtures/nodes.edn` (`#typed`, `:collection`, `#iri` triple object) without altering any existing row IDs.
- **Evaluator & Session (`declare.cljc`, `session.cljc`) and RDF projection (`iri.cljc`, `turtle.cljc`):**
  - Added `:kind` option to `relation`/`def-relation`, vector `:collection` support, `#iri`, `:as` alias symbol expansion (e.g. `owl/Class` -> `vocab.owl/Class`), `ns` `:how`/`:by` provenance propagation, and lazy on-demand transitive loading of `vocab.*` from `resources/kimun/vocab/<p>.clj` via two-phase registration (handling mutually referencing W3C vocabularies such as `rdf` <-> `rdfs` while keeping cycle detection for user contexts).
  - Extended `iri/node-iri`, `iri/literal`, and `turtle/compile-db` for `#iri`, `#typed`, compiled blank nodes (`^_[0-9a-f]{20}$`), salted deterministic RDF lists (`rdf:first`/`rdf:rest`/`rdf:nil`), and `{:provenance? false :relation-meta? false}` roundtrip export.
- **Compiler & CLI (`kimun.lib.rdf.vocab`, `kimun.face.cli.commands.vocab`, `main.cljc`, `kimun/vocab.clj`):**
  - Pure compiler separating RDF/OWL property classes by precedence (`:object` > `:datatype` > `:annotation` > `:property`, reporting conflicts in `:lost`), selecting English-first `rdfs:comment`/`rdfs:label` docstrings, collapsing well-formed `rdf:List`s, canonically naming acyclic blank nodes `_<20 hex>` with deterministic incoming-context disambiguation for structurally identical blank nodes, omitting cyclic blank nodes / R/A/B violations / empty IRIs with categorized `:lost`, and generating deterministic `vocab.<p>` files.
  - Added `kimun vocab compile` and `kimun vocab check` (`:vocab/stale` SHA-256 verification + session load + Turtle export + `engine/isomorphic` check against source-minus-categorized-`:lost`).
  - Anchored all 18 compiled vocabularies to their sources in `kimun/vocab.clj`.

## 3. Compiled Vocabularies & Roundtrip Check (18 / 18 OK)

All 18 vocabularies were compiled twice across independent passes (`sha256-run1.txt` vs `sha256-run2.txt`): **`diff -u` exit code = `0` (byte-identical SHA-256 for all 18)**.
All 18 pass `./bin/kimun vocab check` (`checked: 18, stale: 0, mismatches: 0, ok: true`):

| Prefix | Relations | Propositions | Source triples | Exported triples | Isomorphic full | Isomorphic minus `:lost` | Categorized `:lost` summary | Output SHA-256 (12 hex) |
|---|---:|---:|---:|---:|---|---|---|---|
| `rdf` | 9 | 127 | 127 | 127 | True | True | `{}` | `d7207037c56a` |
| `rdfs` | 9 | 87 | 87 | 87 | True | True | `{}` | `b1967ec6837f` |
| `owl` | 51 | 449 | 450 | 449 | False | True | `{'external-undeclared-predicate': 1}` | `bdab82a14336` |
| `skos` | 28 | 248 | 252 | 252 | True | True | `{}` | `1b991f28e990` |
| `dcterms` | 55 | 673 | 700 | 673 | False | True | `{'external-undeclared-predicate': 27}` | `881703ea4133` |
| `dc` | 15 | 107 | 107 | 107 | True | True | `{}` | `b064dc4a730a` |
| `foaf` | 62 | 556 | 631 | 556 | False | True | `{'external-undeclared-predicate': 75, 'property-kind-conflict': 6}` | `2e03ab7e0277` |
| `prov` | 65 | 950 | 1146 | 1052 | False | True | `{'annotation-with-non-literal': 94}` | `99742fe9356c` |
| `time` | 58 | 1270 | 1296 | 1292 | False | True | `{'annotation-with-non-literal': 1, 'external-undeclared-predicate': 3}` | `9a232d47cfce` |
| `org` | 35 | 717 | 748 | 739 | False | True | `{'annotation-with-non-literal': 1, 'object-with-literal': 8}` | `2d18e87823d9` |
| `dcat` | 37 | 1665 | 1695 | 1673 | False | True | `{'annotation-with-non-literal': 3, 'external-undeclared-predicate': 19}` | `a23978ade2de` |
| `odrl` | 58 | 2069 | 2157 | 2157 | True | True | `{}` | `938007e5bb99` |
| `qudt` | 156 | 2116 | 2150 | 2116 | False | True | `{'annotation-with-non-literal': 2, 'external-undeclared-predicate': 32}` | `e301b3c3023c` |
| `sioc` | 87 | 669 | 669 | 669 | True | True | `{'property-kind-conflict': 2}` | `ef3c2526ea00` |
| `geo` | 34 | 518 | 518 | 518 | True | True | `{}` | `b6bd12091af0` |
| `vcard` | 84 | 808 | 882 | 882 | True | True | `{}` | `4c1d9971208d` |
| `vann` | 6 | 41 | 49 | 41 | False | True | `{'external-undeclared-predicate': 6, 'invalid-iri': 2}` | `9ae11b335c52` |
| `schema` | 1538 | 17515 | 17515 | 17515 | True | True | `{}` | `329ede464f43` |
| **Total** | **2387** | **30585** | **31179** | **30905** | **9/18** | **18/18** | **274 omitted triples + 8 conflict notices = 282** | — |

## 4. `vocab.schema` Performance (`memcap 3`)

- Standalone session load of `(ns s (:require [vocab.schema :as schema]))` (`schema-load.txt`):
  - **Load time:** `3709.3 ms` (~3.71 s, well within the 10 s threshold)
  - **Loaded DB summary:** `{:relations 1994, :propositions 23943, :types 0, :type-bindings 0, :plugins 0, :commands 0}` (1,538 schema relations + transitive RDF/RDFS/OWL/DC/DCTERMS relations & propositions).

## 5. Final Validation Results

- `bb test` (`bb lint` + all 168 namespaces): `rings and docstrings ok: 155 files`, **`Ran 168 namespaces in 295 s: {:test 1303, :pass 12708, :fail 0, :error 0, :namespaces 168}`**
- `bb oracle`: **`14 rows, 0 mismatches`**
- `./bin/kimun include check`: **`ok: true` (`0` findings)**
- `./bin/kimun declare anchors`: **all resolved (`0` broken); existing `kimun/architecture.clj` IDs identical**
- `./bin/kimun vocab check`: **`checked: 18, stale: 0, mismatches: 0, ok: true`**
- `adapters/semantic/.venv/bin/python -m pytest adapters/semantic/tests`: **`10 passed in 0.15s`**
- `prototypes/kimun-web`:
  - `python3 -m pytest bridge/tests`: **`20 passed in 26.13s`**
  - `npx vitest run`: **`Test Files 22 passed (22), Tests 168 passed (168)`**
  - `npm run build`: **passed**
  - `npx playwright test`: **`13 passed (51.0s)`**
