FILE:desk/tasks/task-wrapper-python-de-kimun-python-kimun-sobre-subprocess-envelope-y-serve-http.md
---
sldb:
  by: agent
  at: '2026-12-13T04:35:45Z'
  authority: generated
  via: create_document
id: task-wrapper-python-de-kimun-python-kimun-sobre-subprocess-envelope-y-serve-http
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files:
- python/pyproject.toml
- python/README.md
- python/kimun/__init__.py
- python/kimun/cli.py
- python/kimun/ingest.py
- python/kimun/models.py
- python/kimun/declare.py
- python/kimun/packages.py
- python/kimun/include.py
- python/kimun/serve.py
- python/tests/conftest.py
- python/tests/test_cli.py
- python/tests/test_ingest.py
- python/tests/test_declare.py
- python/tests/test_serve.py
- python/tests/test_real_binary.py
- python/tests/test_surface.py
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Wrapper Python de kimun (python/kimun) sobre subprocess+envelope y serve HTTP

## Rationale

_Explain why this task exists or the business driver behind it._

Owner 2026-12-12: finish wrapper+consumers outside sldb repo, sldb features as plugins on kimun. RS2 contract docs/v2/18 section 6 defines the exact module surface (derived from real pron/deskops usage, inventory runs/research/2026-11-15/reemplazo-sldb/superficie-consumidores.md): kimun.cli (run, envelope_to_exit, Envelope, KimunError, KimunResult), kimun.ingest (ingest_v1, Document, Lost), kimun.models (extract/render/validate), kimun.declare (read/add/anchors/terms/about/generate), kimun.packages (check/list/mount), kimun.include (check/plan), kimun.serve client (health/sense/schema/graph/ast/extract/render/eval_). Rule: subprocess+envelope, no Clojure import, no own state, one place translating exit to exception.

## Goal

_Describe the concrete result this task must produce._

Importable Python package python/kimun implementing every section-6 name over the kimun CLI envelope (subprocess, --format json) and serve HTTP routes (urllib, stdlib only), with KimunError mapping from envelope error type/message/data and process exit codes; pytest suite with fake-binary unit tests plus a real-binary smoke test gated on KIMUN_BIN.

## Scope

_State what is in scope and what is out of scope._

IN: python/pyproject.toml, python/kimun/{__init__,cli,ingest,models,declare,packages,include,serve}.py, python/tests/{test_cli,test_ingest,test_declare,test_serve}.py (fake binary fixture + gated real smoke). OUT: changing consumer repos in SLDB_1, reproducing sldb module paths (sldb.api etc explicitly NOT promised by 18 section 7), Clojure changes unless a missing --format json path blocks (then STOP and report).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Read docs/v2/18 sections 5-6 + envelope/exit contract in docs/v2/06 and src/kimun/face/errors.cljc + ops/envelope.cljc shapes. 2) kimun.cli: find binary (arg/env KIMUN_BIN/PATH 'kimun'), run(argv, project=None, timeout) -> KimunResult(envelope, exit), parse JSON stdout (last JSON object), raise KimunError(type,message,data,exit) when ok=false; helper functions build argv with --format json in the position sibling commands accept (verify against real binary --help per group). 3) Thin typed wrappers per module delegating to cli.run with exact subcommands from section 6 table; serve client over urllib to routes in face/http/routes.cljc:268-289 (GET health/sense/schema/graph/ast/extract, POST render/eval/save/db-query as applicable — verify each route+method in code). 4) Tests: fake binary python script emitting canned envelopes/exit codes (unit, always run); real smoke only when KIMUN_BIN env set (declare read on tmp project). 5) pyproject: stdlib-only runtime deps, version read from ../resources/VERSION if packaging allows else static 2.0.0a1 matching.

## Validation

_List the checks required before this task can close._

- python3 -m pytest python/tests -q
- bb lint

## Done When

_Name the observable condition that makes the task complete._

pytest python/tests green without KIMUN_BIN (fake binary) and with KIMUN_BIN=<repo bundle or bin/kimun> (real smoke); every section-6 name importable; no sldb import anywhere in python/.

FILE:instruccion
Preflight solo-TaskDoc de la tarea task-wrapper-python-de-kimun-python-kimun-sobre-subprocess-envelope-y-serve-http: reformula el encargo tal como lo leería un ejecutor sin ningún otro contexto, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

