---
sldb:
  by: agent
  at: '2026-12-22T18:42:11Z'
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
depends_on: []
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

El lanzador del paquete instalado respeta KIMUN_SEMANTIC_PYTHON como bin/kimun; y se decide si stores ingest --from-v1 se retira (lo coherente con 'no hay legacy') o se actualiza, y se aplica.

## Scope

_State what is in scope and what is out of scope._

scripts/ de empaquetado y lanzador del paquete instalado, resolución del intérprete semántico, bases/cli (stores ingest) y tests. Fuera de alcance: decidir el formato futuro del store de sldb.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- bb lint
- bb test kimun.cli.release-test
- bb test kimun.cli.commands.stores-test

## Done When

_Name the observable condition that makes the task complete._

Con KIMUN_SEMANTIC_PYTHON apuntando a un intérprete válido, el paquete instalado corre el adaptador semántico; stores ingest --from-v1 ya no existe o lee el store actual, con test; bb lint y tests tocados en verde.
