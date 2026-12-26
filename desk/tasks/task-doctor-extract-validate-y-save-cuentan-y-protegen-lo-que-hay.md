---
sldb:
  by: agent
  at: '2026-12-26T15:17:33Z'
  authority: generated
  via: create_document
id: task-doctor-extract-validate-y-save-cuentan-y-protegen-lo-que-hay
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

# doctor, extract, validate y save cuentan y protegen lo que hay

## Rationale

_Explain why this task exists or the business driver behind it._

La cuarta prueba de uso (2026-12-26) halló que doctor informa cada ancla a un archivo borrado dos veces, como anchors/file-missing y como anchors/loose con un remedio que no sirve; que extract y validate rechazan 9 documentos de deskops que fields get y models list leen; y que POST /save sin expected pisa una edición hecha a mano y responde 200.

## Goal

_Describe the concrete result this task must produce._

Un hallazgo se cuenta una vez con un remedio que sirve, las caras que leen un documento coinciden en si es válido, y la web no pisa cambios que no vio.

## Scope

_State what is in scope and what is out of scope._

Dentro: las reglas anchors de doctor, extract y validate frente a la proyección, y /save. Fuera: la lentitud y los documentos de deskops.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Tests que fallen hoy por cada caso. 2) Un ancla cuyo archivo no existe es solo file-missing. 3) Hallar por qué difieren extract/validate y la proyección, y que usen la misma regla o que el mensaje diga la diferencia real. 4) /save sobre un archivo existente sin expected se rechaza como conflicto y dice qué falta; la interfaz web sigue mandándolo.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Sobre el clon de deskops doctor cuenta 269 anclas a archivos borrados una sola vez, extract, validate y fields get coinciden en los 9 documentos, y /save sin expected no cambia un archivo existente.
