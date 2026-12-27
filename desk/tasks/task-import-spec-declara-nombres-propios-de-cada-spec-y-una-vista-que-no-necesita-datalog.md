---
sldb:
  by: agent
  at: '2026-12-27T02:27:08Z'
  authority: generated
  via: create_document
id: task-import-spec-declara-nombres-propios-de-cada-spec-y-una-vista-que-no-necesita-datalog
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/06-superficies-y-cli.md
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

# import-spec declara nombres propios de cada spec y una vista que no necesita Datalog

## Rationale

_Explain why this task exists or the business driver behind it._

legos no puede usar import-spec: un spec component falla bajo Babashka porque su vista usa Datalog, y dos máquinas con un estado del mismo nombre mezclan sus transiciones sin aviso.

## Goal

_Describe the concrete result this task must produce._

Dos specs importados en un proyecto no se mezclan aunque compartan ids, y un spec component se importa y compara bajo Babashka.

## Scope

_State what is in scope and what is out of scope._

components/notation (spec_import, spec_export, spec_diff, notation), components/views (id local de un término) y docs/v2/06. No cambia los specs que exporta un término sin id local.

## Implementation Path

_Outline the expected implementation route or affected surface._

Cada estado y nodo se declara con el prefijo de su spec y su id como dcterms/identifier; la exportación usa ese id; la vista component elige por jerarquía; spec-diff toma como entity ausente el título.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Dos máquinas y dos component con ids repetidos vuelven iguales en el mismo proyecto; import-spec de un component funciona bajo bb; un state sin entity no difiere recién importado.
