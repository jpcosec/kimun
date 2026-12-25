FILE:desk/tasks/task-guardar-revertir-y-consultar-dicen-lo-que-paso.md
---
sldb:
  by: agent
  at: '2026-12-25T09:41:44Z'
  authority: generated
  via: create_document
id: task-guardar-revertir-y-consultar-dicen-lo-que-paso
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

# Guardar, revertir y consultar dicen lo que pasó

## Rationale

_Explain why this task exists or the business driver behind it._

La prueba de uso del 2026-12-25 encontró que POST /save rechaza los ids que entrega GET /graph si el documento está en una carpeta, que history revert en conflicto responde ok sin haber hecho nada, que revertir por HTTP responde 200 con cuerpo vacío, y que graph responde cero resultados ante un nombre que no existe en vez de decirlo.

## Goal

_Describe the concrete result this task must produce._

Quien usa la CLI o HTTP recibe una respuesta que dice qué pasó, y un id que kimun entrega sirve para volver a pedírselo.

## Scope

_State what is in scope and what is out of scope._

Dentro: http, journal, command y graph-model en lo que toca a estos cuatro casos, sus tests y docs/v2/06. Fuera: la seguridad que impide salir del proyecto, que se mantiene, y cambiar el formato de las respuestas que hoy son correctas.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Un test que falle hoy por cada caso. 2) /save acepta rutas relativas dentro del proyecto, con el mismo control de escape que ya usan las otras rutas. 3) Un revert en conflicto falla con su tipo, los archivos y el código que corresponde, en CLI y HTTP. 4) El revert por HTTP devuelve lo que hizo. 5) Un nodo o relación desconocidos se dicen, con los nombres parecidos si los hay.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Los cuatro casos de la prueba de uso responden bien, un intento de escribir fuera del proyecto sigue rechazado, y docs/v2/06 dice lo que hace el código.

FILE:instruccion
Revisión en frío preflight de la tarea task-guardar-revertir-y-consultar-dicen-lo-que-paso. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
