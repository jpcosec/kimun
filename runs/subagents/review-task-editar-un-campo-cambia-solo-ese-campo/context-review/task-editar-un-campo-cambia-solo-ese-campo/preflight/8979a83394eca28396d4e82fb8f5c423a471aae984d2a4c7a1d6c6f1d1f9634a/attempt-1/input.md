FILE:desk/tasks/task-editar-un-campo-cambia-solo-ese-campo.md
---
sldb:
  by: agent
  at: '2026-12-25T16:55:05Z'
  authority: generated
  via: create_document
id: task-editar-un-campo-cambia-solo-ese-campo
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

# Editar un campo cambia solo ese campo

## Rationale

_Explain why this task exists or the business driver behind it._

En la tercera prueba de uso del 2026-12-25, fields set sobre documentos de deskops con declaraciones corregidas borró en silencio el bloque sldb y campos vacíos que la proyección no declara, incluso al escribir el mismo valor que ya había. Guardar una lista vacía de bloques deja el archivo vacío. Además la web entrega .git/config si se pide por un enlace simbólico dentro del proyecto.

## Goal

_Describe the concrete result this task must produce._

Editar un campo deja todo el resto del documento byte por byte igual, y la web no lee lo que tiene prohibido por ningún camino.

## Scope

_State what is in scope and what is out of scope._

Dentro: fields set y las ediciones de campos de la web y del SDK, save-blocks!, la regla de rutas de lectura de http, sus tests y docs/v2/06. Fuera: render de un documento nuevo desde datos, y las declaraciones de deskops.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy por cada caso, con frontmatter que tiene claves no declaradas, anidadas, vacías, comentarios y orden propio. 2) Editar un campo reemplaza solo el tramo de ese campo en el texto; el mismo valor no escribe nada. 3) Si el tramo no se puede ubicar sin ambigüedad, falla y no escribe. 4) Antes de escribir se comprueba que todo lo demás quedó igual. 5) Una lista vacía de bloques sobre un archivo con contenido se rechaza. 6) La regla de rutas de lectura mira la ruta real.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Sobre todos los documentos con proyección de un clon de deskops corregido, escribir el valor que ya tenían cambia cero bytes y cambiar uno solo toca sus líneas; ningún enlace entrega archivos de .git.

FILE:instruccion
Revisión en frío preflight de la tarea task-editar-un-campo-cambia-solo-ese-campo. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
