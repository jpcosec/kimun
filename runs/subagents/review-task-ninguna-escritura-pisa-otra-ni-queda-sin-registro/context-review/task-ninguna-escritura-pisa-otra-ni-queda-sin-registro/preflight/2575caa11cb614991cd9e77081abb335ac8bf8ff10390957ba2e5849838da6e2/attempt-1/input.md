FILE:desk/tasks/task-ninguna-escritura-pisa-otra-ni-queda-sin-registro.md
---
sldb:
  by: agent
  at: '2026-12-25T14:32:49Z'
  authority: generated
  via: create_document
id: task-ninguna-escritura-pisa-otra-ni-queda-sin-registro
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

# Ninguna escritura pisa otra ni queda sin registro

## Rationale

_Explain why this task exists or the business driver behind it._

En la segunda prueba de uso del 2026-12-25, POST /api/author/save pisó un archivo existente sin pedir su hash y sin mirar el que se le mandó, y matar el servicio durante una edición dejó en 4 de 14 intentos el archivo escrito sin actividad, de modo que no se puede deshacer. Además eval respondió lo viejo tras una edición que conserva fecha y tamaño, y stores health dijo ok con documentos ilegibles.

## Goal

_Describe the concrete result this task must produce._

Toda escritura sobre un archivo existente comprueba qué había, toda escritura hecha se puede deshacer aunque el proceso muera, y kimun ve todo cambio de contenido.

## Scope

_State what is in scope and what is out of scope._

Dentro: guardado de la web, journal, la vigilancia de archivos de workspace, health, sus tests y docs/v2/06. Fuera: la UI, y el formato de las actividades salvo lo necesario para recuperar una a medias.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy por cada caso. 2) /api/author/save sobre un archivo existente exige expected_hash y un hash viejo es conflicto; crear uno nuevo no lo pide. 3) La intención de escribir se registra antes de tocar el archivo y, tras un cierre abrupto, la siguiente apertura completa o descarta el registro según lo que haya en disco. 4) La firma de un archivo distingue un cambio que conserva fecha y tamaño. 5) health dice cuántos documentos no se pudieron leer.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Matar el servicio en cualquier punto de una escritura deja el archivo intacto o un cambio que history revert deshace; ningún guardado pisa otro en silencio; eval ve una edición hecha con touch -r.

FILE:instruccion
Revisión en frío preflight de la tarea task-ninguna-escritura-pisa-otra-ni-queda-sin-registro. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
