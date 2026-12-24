FILE:desk/tasks/task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir.md
---
sldb:
  by: agent
  at: '2026-12-24T15:27:03Z'
  authority: generated
  via: save_document_payload
id: task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- desk/inbox/20261217-020320-suggestion-lo-que-specir-necesita-de-kimun-para-juzgar-un-store-de-sldb-contra-su-spec.md@73df0ca8
depends_on:
- task-partir-rdf-por-lo-que-cada-parte-es
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
closeout_evidence:
- tests
- commit
---

# El paquete instalado no encuentra el adaptador semántico aunque KIMUN_SEMANTIC_PYTHON exista; decidir la suerte de stores ingest --from-v1

## Rationale

_Explain why this task exists or the business driver behind it._

El paquete instalado ~/.local/kimun-2.0.0-alpha.1 responde 'the semantic adapter is not installed: no interpreter at …/adapters/semantic/.venv/bin/python' aunque KIMUN_SEMANTIC_PYTHON apunta a un intérprete que existe y tiene pyshacl 0.40.2; el lanzador del repo (bin/kimun) sí lo encuentra. Aparte, stores ingest --from-v1 lee los shards core/documents/*.yaml que sldb dejó de escribir el 2026-12-14: con un store actual lee 0 documentos.

## Goal

_Describe the concrete result this task must produce._

Con KIMUN_SEMANTIC_PYTHON apuntando a un intérprete con las dependencias, el paquete instalado corre el adaptador semántico; y stores ingest --from-v1 se retira entero (decisión de JP, 2026-12-24).

## Scope

_State what is in scope and what is out of scope._

1) scripts/release.clj (el paquete y sus lanzadores), el process.cljc que arranca el adaptador (tras partir rdf: components/semantic-engine/src/kimun/semantic_engine/process.cljc) y docs/v2/08-distribucion.md. 2) Se borran components/sldb-v1, el subcomando ingest y la opción --from-v1 en bases/cli (commands/stores.cljc, specs.cljc, main.cljc), python/kimun/ingest.py y su test, y sus menciones en deps.edn, bb.edn, projects/*/deps.edn, python/README.md y docs/v2 (06, 18). Fuera de alcance: empaquetar un Python o sus dependencias, y leer el formato actual del store de sldb.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) La causa: el paquete no trae adapters/semantic/kimun_semantic y process.cljc lo busca junto al checkout, que dentro de un jar no existe; el error culpa al intérprete aunque lo que falta es el paquete Python. release.clj copia los .py versionados de kimun_semantic y requirements.txt y .lock a <paquete>/adapters/semantic; los lanzadores exportan KIMUN_SEMANTIC_ADAPTER con esa carpeta; adapter-dir usa esa variable si está, y si no, la ruta del checkout. El mensaje de :semantic/unavailable dice cuál de los dos falta, y el paquete no trae venv: sin KIMUN_SEMANTIC_PYTHON pide esa variable. 2) Se borra el lector v1 sin dejar alias: la opción pasa a ser desconocida. Test: en release-test, el paquete extraído corre kimun sparql con KIMUN_SEMANTIC_PYTHON puesto al intérprete del repo, sin acceso al checkout; se salta si no hay intérprete, salvo en CI.

## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.cli.release-test kimun.cli.commands.stores-test kimun.cli.main-test
- bb test kimun.semantic-engine kimun.rdf
- bb test-python

## Done When

_Name the observable condition that makes the task complete._

El paquete extraído corre el adaptador semántico con KIMUN_SEMANTIC_PYTHON, con test; stores ingest y --from-v1 no existen ni quedan menciones en código o docs vigentes; todas las líneas de Validation en verde.

FILE:instruccion
Cold-bundle de la tarea task-el-paquete-instalado-no-encuentra-el-adaptador-semantico-aunque-kimun-semantic-python-exista-decidir: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
