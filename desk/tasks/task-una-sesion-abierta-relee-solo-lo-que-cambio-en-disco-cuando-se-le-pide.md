---
sldb:
  by: agent
  at: '2026-12-30T06:41:57Z'
  authority: generated
  via: create_document
id: task-una-sesion-abierta-relee-solo-lo-que-cambio-en-disco-cuando-se-le-pide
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

# Una sesión abierta relee solo lo que cambió en disco cuando se le pide

## Rationale

_Explain why this task exists or the business driver behind it._

legos (2026-12-30) abre una sesión y la persona edita la carpeta mientras pregunta: la sesión no ve la edición, y reload! rehace todo, de 4 a 15 s según el proyecto. El servicio residente ya relee solo lo cambiado entre comandos; quien usa el SDK no tiene cómo pedirlo.

## Goal

_Describe the concrete result this task must produce._

Una función del SDK compara el disco con lo que la sesión ya vio, incluidas las carpetas de :sources, y relee solo lo agregado, editado o borrado.

## Scope

_State what is in scope and what is out of scope._

components/project-session, components/journal (la función junto a reload!) y sus tests. Reusa la marca (watermark) y la vía incremental que ya existen; no agrega otra forma de detectar cambios. Si cambió una declaración, recarga completa como hoy.

## Implementation Path

_Outline the expected implementation route or affected surface._

(refresh!) en el grupo de reload!: contesta qué rutas cambiaron y cuáles se borraron.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tras agregar, editar y borrar un archivo dentro del proyecto y en una carpeta de :sources, la sesión queda igual que tras reload!; sin cambios no relee nada; medido antes y después con unos 3.000 archivos.
