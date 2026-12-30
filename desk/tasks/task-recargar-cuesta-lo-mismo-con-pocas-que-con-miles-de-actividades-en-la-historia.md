---
sldb:
  by: agent
  at: '2026-12-30T15:31:02Z'
  authority: generated
  via: create_document
id: task-recargar-cuesta-lo-mismo-con-pocas-que-con-miles-de-actividades-en-la-historia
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

# Recargar cuesta lo mismo con pocas que con miles de actividades en la historia

## Rationale

_Explain why this task exists or the business driver behind it._

Cada reload! rehace el espejo de actividades de la sesión y para eso lanza un proceso git por cada actividad de la historia, aunque ya estén en la sesión: legos contó 12 procesos con 7 actividades y 54 con 49 (retract!: 29 y 71). Un proyecto se pone más lento con el uso.

## Goal

_Describe the concrete result this task must produce._

El número de procesos git de reload!, retract! y de leer las actividades no depende de cuántas actividades haya en la historia, con las mismas respuestas de hoy.

## Scope

_State what is in scope and what is out of scope._

components/journal: leer las actividades de refs/kimun/activities con una cantidad fija de procesos git (por ejemplo un solo git cat-file --batch). Mismo orden, mismos datos, mismos errores y mismo comportamiento sin git. Fuera de alcance: los procesos fijos de cada escritura y retirar varias proposiciones en una sola escritura.

## Implementation Path

_Outline the expected implementation route or affected surface._

Partir por logged-activities y rebuild-mirror! en components/journal/src/kimun/journal/core.cljc. Una actividad ya escrita en su commit no cambia. Un test cuenta los procesos git con dos tamaños de historia.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test falla en main y pasa con el cambio: la cantidad de procesos git de una recarga es igual con 5 que con 50 actividades. activities, revert! y el espejo de la sesión responden lo mismo que antes. bb lint y bb test verdes.
