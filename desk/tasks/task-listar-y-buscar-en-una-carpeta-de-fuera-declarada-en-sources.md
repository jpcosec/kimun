---
sldb:
  by: agent
  at: '2026-12-30T14:13:02Z'
  authority: generated
  via: create_document
id: task-listar-y-buscar-en-una-carpeta-de-fuera-declarada-en-sources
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

# Listar y buscar en una carpeta de fuera declarada en sources

## Rationale

_Explain why this task exists or the business driver behind it._

legos (2026-12-30) necesita buscar en una carpeta declarada en :sources desde el servicio; (list-files), (grep …) y kimun grep solo miran bajo la raíz, aunque los reading ya leen esas carpetas por su nombre @nombre/….

## Goal

_Describe the concrete result this task must produce._

(list-files), (grep …), kimun grep y GET /api/grep aceptan rutas @nombre/… de las fuentes declaradas, solo para leer.

## Scope

_State what is in scope and what is out of scope._

project-files (list-files y grep) y sus superficies. Sin nombrar una fuente, el resultado es el de hoy. Respeta el límite, las exclusiones y lo ignorado de la fuente.

## Implementation Path

_Outline the expected implementation route or affected surface._

Usar el mismo recorrido de fuentes que los reading (include/source-tree). :looked dice qué fuente se miró. Un nombre no declarado es un error que lista los declarados.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tests: buscar en una fuente, glob @nombre/**, nombre no declarado, un enlace que sale de la fuente no se sigue, y sin fuentes el resultado no cambia.
