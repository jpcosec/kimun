---
sldb:
  by: agent
  at: '2026-12-30T16:18:15Z'
  authority: generated
  via: create_document
id: task-q-y-about-pueden-responder-solo-con-lo-que-sigue-en-pie-tras-replaces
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

# q y about pueden responder solo con lo que sigue en pie tras :replaces

## Rationale

_Explain why this task exists or the business driver behind it._

Una proposición reemplazada con :replaces sigue saliendo en q y en about sin ninguna marca; validate-shapes, las vistas y las máquinas de estados ya la descartan. Quien consulta espera lo que vale hoy, y legos tuvo que filtrarlo por su cuenta.

## Goal

_Describe the concrete result this task must produce._

Quien consulta puede pedir solo lo que sigue en pie, y la respuesta dice cuántas proposiciones quedaron fuera y cuáles las reemplazan.

## Scope

_State what is in scope and what is out of scope._

Una opción en q y about del SDK y de la CLI que descarta lo reemplazado con la función que ya existe (support/replaced-ids). La respuesta por defecto no cambia. Seguir el átomo atom-lo-no-vigente-deja-de-juzgar-y-de-contar-y-kimun-dice-cual-y-por-que: nada se borra y se dice qué quedó fuera. Fuera de alcance: cambiar el juicio de check, que es de otra tarea.

## Implementation Path

_Outline the expected implementation route or affected surface._

Ver si kimun.proposition.validity debe entrar en la misma opción, para no tener dos nociones de vigente. Volver a un valor anterior con :replaces lo deja otra vez en pie.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tests: con la opción sale solo el valor actual tras uno y dos reemplazos y tras volver al primero; sin ella, la respuesta es la de hoy; la respuesta dice cuántas quedaron fuera. bb lint y bb test verdes.
