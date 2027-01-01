---
sldb:
  by: agent
  at: '2027-01-01T22:37:05Z'
  authority: generated
  via: save_document_payload
id: task-la-notacion-component-no-repite-un-hijo-en-contains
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

# La notacion component no repite un hijo en contains

## Rationale

_Explain why this task exists or the business driver behind it._

legos (2026-12-30): con pkg, pkg.a y «pkg hasPart pkg.a», export-check escribe pkg_a dos veces en el contains de pkg.

## Goal

_Describe the concrete result this task must produce._

Cada hijo sale una vez en contains, en state y component.

## Scope

_State what is in scope and what is out of scope._

notation (contains-map y quien lo usa). No cambia lo que se informa como perdido.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leído el 2027-01-01, sin reproducir: contains-map (components/notation/src/kimun/notation/spec_export.cljc) agrega el hijo por cada enlace dibujado como contención, sin quitar repetidos; con el nombre con punto y hasPart llegan dos enlaces del mismo par. Lo usan state-data y component-data, así que corregirlo ahí cubre los dos. 1. Test que falle antes con el caso de legos (pkg, pkg.a, «pkg hasPart pkg.a»), en state y en component. 2. Cada hijo una vez, en el orden de la primera aparición. 3. export-check sigue sin diferencias y lo informado como perdido no cambia.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test con el caso de legos da una sola vez pkg_a y la ida y vuelta no muestra diferencias.
