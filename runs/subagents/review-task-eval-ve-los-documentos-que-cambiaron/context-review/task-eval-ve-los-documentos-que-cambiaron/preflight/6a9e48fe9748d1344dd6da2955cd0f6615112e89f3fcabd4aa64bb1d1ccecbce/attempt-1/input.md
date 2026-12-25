FILE:desk/tasks/task-eval-ve-los-documentos-que-cambiaron.md
---
sldb:
  by: agent
  at: '2026-12-25T09:41:30Z'
  authority: generated
  via: create_document
id: task-eval-ve-los-documentos-que-cambiaron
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

# eval ve los documentos que cambiaron

## Rationale

_Explain why this task exists or the business driver behind it._

Tras editar un documento que lee un reading, eval sigue respondiendo lo viejo hasta reiniciar el servicio. Entró con eeeef042 (comprobado commit por commit sobre deskops): una sesión abierta desde la base no recupera los lectores declarados, y el servicio deja de vigilar los archivos que ellos leen. La suite no lo cubría.

## Goal

_Describe the concrete result this task must produce._

Lo que responde el servicio corresponde siempre a los archivos como están, se haya abierto la sesión desde la base o no.

## Scope

_State what is in scope and what is out of scope._

Dentro: project-session, workspace y sus tests, más un test por el servicio. Fuera: cambiar cómo se guarda la base, rendimiento más allá de no empeorarlo.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy: proyecto con reading, abrir, cerrar el servicio, reabrir desde la base, editar un documento, preguntar. 2) Que las tres formas de abrir desde la base dejen los lectores conocidos. 3) Que un alcance desconocido signifique vigilar todo, nunca nada. 4) Revisar los otros usos del alcance y de los lectores con la misma pregunta.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Editar, crear y borrar un documento leído por un reading se ve en eval, sparql, graph y /db/query sin reiniciar, con base, con --memory y mezclando ambas. Abrir y reabrir no tardan más que antes.

FILE:instruccion
Revisión en frío preflight de la tarea task-eval-ve-los-documentos-que-cambiaron. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
