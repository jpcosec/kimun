---
sldb:
  by: agent
  at: '2026-12-30T09:01:42Z'
  authority: generated
  via: create_document
id: task-grep-dice-donde-busco-y-que-dejo-fuera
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

# grep dice dónde buscó y qué dejó fuera

## Rationale

_Explain why this task exists or the business driver behind it._

La respuesta de kimun grep trae :files-searched y nada más. Quien ve que el número cambia entre dos corridas no puede saber qué raíz, qué globs ni qué exclusiones se aplicaron (reportado por una prueba con 23 agentes, 2026-12-30).

## Goal

_Describe the concrete result this task must produce._

La respuesta dice la raíz, los globs aplicados, las carpetas de :sources incluidas y cuántos archivos se saltaron y por qué (ignorados por git no se cuentan: se dice que no se miran).

## Scope

_State what is in scope and what is out of scope._

components/grep o donde viva grep, su texto y su ayuda. No cambia qué se busca.

## Implementation Path

_Outline the expected implementation route or affected surface._

Agregar los campos al mismo mapa de la respuesta, sin quitar los de hoy.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un grep con --glob muestra raíz, globs, buscados y saltados con motivo; los campos de hoy siguen iguales.
