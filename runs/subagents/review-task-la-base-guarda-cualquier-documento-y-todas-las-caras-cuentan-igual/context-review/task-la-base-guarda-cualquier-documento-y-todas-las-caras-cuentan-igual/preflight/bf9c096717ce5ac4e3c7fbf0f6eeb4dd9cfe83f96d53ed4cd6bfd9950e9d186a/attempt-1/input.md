FILE:desk/tasks/task-la-base-guarda-cualquier-documento-y-todas-las-caras-cuentan-igual.md
---
sldb:
  by: agent
  at: '2026-12-25T16:55:19Z'
  authority: generated
  via: create_document
id: task-la-base-guarda-cualquier-documento-y-todas-las-caras-cuentan-igual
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

# La base guarda cualquier documento y todas las caras cuentan igual

## Rationale

_Explain why this task exists or the business driver behind it._

En la tercera prueba de uso, un texto de más de 4096 caracteres impidió guardar la base entera: cada apertura volvió a leer todo, health tardó hasta 25 segundos y el servicio llegó a 1,6 GB. Y cuando un lector y una proyección dicen lo mismo, eval y graph cuentan 6 donde sparql cuenta 3.

## Goal

_Describe the concrete result this task must produce._

Ningún documento legible impide guardar la base, y la misma pregunta da la misma cuenta en eval, graph y sparql.

## Scope

_State what is in scope and what is out of scope._

Dentro: cómo se guardan los valores largos, la identidad de una proposición afirmada por dos vías, sus tests y docs/v2. Fuera: cambiar de motor, y buscar dentro de los textos largos.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy por cada caso. 2) Un valor que pasa el límite del motor se guarda completo por otra vía y se lee idéntico; igualdad y unión siguen funcionando. 3) Encontrar por qué una misma relación entre los mismos nodos sale dos veces y dejar una proposición con sus dos fuentes. 4) Comparar las tres caras sobre un proyecto con lector y proyección. 5) Medir apertura, memoria y tamaño de la base antes y después.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

deskops con las declaraciones corregidas se guarda sin avisos y reabre sin releer todo, y eval, graph y sparql dan la misma cuenta en cada relación.

FILE:instruccion
Revisión en frío preflight de la tarea task-la-base-guarda-cualquier-documento-y-todas-las-caras-cuentan-igual. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
