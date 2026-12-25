FILE:desk/tasks/task-la-base-guardada-corresponde-siempre-a-los-documentos-que-dice.md
---
sldb:
  by: agent
  at: '2026-12-25T12:24:34Z'
  authority: generated
  via: create_document
id: task-la-base-guardada-corresponde-siempre-a-los-documentos-que-dice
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

# La base guardada corresponde siempre a los documentos que dice

## Rationale

_Explain why this task exists or the business driver behind it._

Con el servicio abierto se edita un documento y se consulta; se apaga el servicio y se revierte la edición. Al volver a abrir, kimun responde la versión editada: la sincronización en caliente guarda las proposiciones en la base sin avanzar la marca que dice a qué archivos corresponden, y al abrir la marca vieja calza con el disco.

## Goal

_Describe the concrete result this task must produce._

Al abrir desde la base, lo que responde kimun corresponde a los documentos que hay en disco, haya pasado lo que haya pasado antes con el servicio.

## Scope

_State what is in scope and what is out of scope._

Dentro: la sincronización en caliente, la marca de la base, la lista de problemas guardada, el cierre abrupto entre escrituras, y sus tests. Fuera: el formato de la base salvo la marca, y las sesiones en memoria.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy: editar con el servicio arriba, consultar, apagar, revertir, abrir. 2) Toda transacción que cambie proposiciones leídas de archivos lleva en la misma transacción la marca de los archivos que leyó. 3) Lo mismo para crear, borrar, declare add y remove, y guardar desde la web. 4) Un cierre abrupto en cualquier punto deja una base cuya marca dice la verdad. 5) Medir el costo por edición.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Ninguna secuencia de editar, crear, borrar, cambiar de rama, matar el servicio y volver a abrir deja respuestas distintas de las de una base construida desde cero.

FILE:instruccion
Revisión en frío preflight de la tarea task-la-base-guardada-corresponde-siempre-a-los-documentos-que-dice. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
