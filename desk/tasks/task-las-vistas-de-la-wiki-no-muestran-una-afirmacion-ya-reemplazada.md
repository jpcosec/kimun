---
sldb:
  by: agent
  at: '2026-12-31T07:30:39Z'
  authority: generated
  via: create_document
id: task-las-vistas-de-la-wiki-no-muestran-una-afirmacion-ya-reemplazada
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

# Las vistas de la wiki no muestran una afirmación ya reemplazada

## Rationale

_Explain why this task exists or the business driver behind it._

wiki-clashes y wiki-scope-mixes siguen mostrando como choque una wiki/Claim corregida con :replaces. Las vistas corren en Datalog y sus datos no dicen qué fue reemplazado; q y about ya lo descartan con :standing. Comprobado con un test el 2026-12-31.

## Goal

_Describe the concrete result this task must produce._

Una vista puede pedir solo lo que sigue en pie, y las dos de wiki/core lo piden.

## Scope

_State what is in scope and what is out of scope._

def-view y el motor que corre las vistas, wiki/core y docs/guia-wiki.md. Las otras vistas responden igual que hoy.

## Implementation Path

_Outline the expected implementation route or affected surface._

1. Que la vista declare :standing true y su consulta corra sobre la misma selección que usan q y about (kimun.session.session, standing), sin una segunda noción de lo que está en pie. 2. La respuesta dice cuántas quedaron fuera y por qué. 3. Subir la versión de wiki/core y su sha.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Un test con una Claim corregida con :replaces falla antes y pasa después en las dos vistas; con 1.000 afirmaciones el tiempo no empeora.
