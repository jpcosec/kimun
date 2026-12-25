FILE:desk/tasks/task-doctor-dice-pocas-cosas-y-ciertas.md
---
sldb:
  by: agent
  at: '2026-12-25T09:45:41Z'
  authority: generated
  via: create_document
id: task-doctor-dice-pocas-cosas-y-ciertas
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/principios.md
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

# doctor dice pocas cosas y ciertas

## Rationale

_Explain why this task exists or the business driver behind it._

Sobre deskops doctor entrega 4382 errores en 3,2 MB. Los 820 types/invalid son documentos que dicen ser de una clase que nadie declaró, algo que kimun permite por principio. Los 3561 de formas repiten unas pocas causas, una vez por documento y con un mensaje que no nombra el campo. Un ejemplo citado como código cuenta como link roto.

## Goal

_Describe the concrete result this task must produce._

doctor separa lo que está mal de lo que falta declarar y agrupa lo que tiene la misma causa, de modo que se pueda leer y actuar.

## Scope

_State what is in scope and what is out of scope._

Dentro: doctor, typing y el parser de links en estos casos, sus tests y docs/v2/06. Fuera: el motor SHACL, las declaraciones de deskops, y types check salvo que comparta la misma regla.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Una clase usada en isa sin declararse deja de ser error: un aviso por clase, con cuántos nodos la usan y un ejemplo. 2) Las violaciones de una misma forma y propiedad se juntan en un hallazgo con cantidad y ejemplos, nombrando la forma, el campo y qué se esperaba. 3) Un comando para ver el detalle completo. 4) Los links dentro de código no se leen como links. 5) Un tipo asignado con bind-type que no existe sigue siendo error.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

En deskops el resumen de doctor cabe en una pantalla y nombra cada causa una vez; el detalle sigue disponible; el código de salida distingue errores de avisos como hoy.

FILE:instruccion
Revisión en frío preflight de la tarea task-doctor-dice-pocas-cosas-y-ciertas. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
