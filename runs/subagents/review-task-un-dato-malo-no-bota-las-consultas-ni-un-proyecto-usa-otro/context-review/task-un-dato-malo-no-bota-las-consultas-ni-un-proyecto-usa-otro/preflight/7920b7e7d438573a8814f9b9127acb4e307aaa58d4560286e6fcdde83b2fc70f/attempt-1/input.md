FILE:desk/tasks/task-un-dato-malo-no-bota-las-consultas-ni-un-proyecto-usa-otro.md
---
sldb:
  by: agent
  at: '2026-12-25T09:45:25Z'
  authority: generated
  via: create_document
id: task-un-dato-malo-no-bota-las-consultas-ni-un-proyecto-usa-otro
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

# Un dato malo no bota las consultas ni un proyecto usa otro

## Rationale

_Explain why this task exists or the business driver behind it._

En la prueba de uso del 2026-12-25 un documento sin permiso de lectura terminó declare read con un error inesperado, un valor inválido en una nota hizo fallar toda consulta y también el comando que lo arreglaba, y un frontmatter roto desapareció sin aviso. Además, un proyecto sin carpeta kimun/ adopta la de una carpeta superior aunque esté en otro repositorio, y declare add escribiría ahí.

## Goal

_Describe the concrete result this task must produce._

Un documento malo se reporta y el resto del proyecto responde; un proyecto nunca usa declaraciones de fuera de su repositorio.

## Scope

_State what is in scope and what is out of scope._

Dentro: lectura de documentos y proyecciones, búsqueda de la raíz, sus tests y docs/v2/06. Fuera: errores en los archivos de declaraciones, que siguen deteniendo con su mensaje, y el modo --tolerant.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy por cada caso. 2) Lo que no se puede leer o convertir va a reading-errors con archivo, campo y causa, y sus proposiciones no entran. 3) Las consultas responden y avisan que hubo documentos con problemas. 4) La búsqueda de la raíz se detiene en el repositorio git del directorio actual. 5) Una sola función calcula la raíz.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Los cuatro casos de la prueba responden bien, fields set puede arreglar una nota con un valor inválido, y ningún comando lee ni escribe en un kimun/ de fuera del repositorio.

FILE:instruccion
Revisión en frío preflight de la tarea task-un-dato-malo-no-bota-las-consultas-ni-un-proyecto-usa-otro. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
