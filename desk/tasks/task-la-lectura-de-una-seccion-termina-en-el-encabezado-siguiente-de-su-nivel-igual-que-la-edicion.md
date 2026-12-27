---
sldb:
  by: agent
  at: '2026-12-27T05:59:40Z'
  authority: generated
  via: create_document
id: task-la-lectura-de-una-seccion-termina-en-el-encabezado-siguiente-de-su-nivel-igual-que-la-edicion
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

# La lectura de una sección termina en el encabezado siguiente de su nivel, igual que la edición

## Rationale

_Explain why this task exists or the business driver behind it._

Al leer un documento, la última sección de una plantilla se lleva todo hasta el fin del archivo, incluidas secciones que la plantilla no declara; el hecho observado queda falso. Al editar, patch/section ya corta en el siguiente encabezado del mismo nivel o superior, así que leer y editar no coinciden y fields set rechaza el campo.

## Goal

_Describe the concrete result this task must produce._

El valor leído de una sección es el mismo tramo que la edición toca: desde su encabezado hasta el siguiente encabezado del mismo nivel o superior. Las secciones que la plantilla no declara quedan en el archivo y no entran a ningún campo.

## Scope

_State what is in scope and what is out of scope._

components/selector, components/extractor, components/typed-document y sus tests; docs/v2 donde se describa. No cambia el formato de las plantillas ni qué campos existen.

## Implementation Path

_Outline the expected implementation route or affected surface._

Fijar la regla en un solo lugar que usen lectura y edición. La prueba the-noise-is-swallowed-into-a-field-value-under-the-parent fija el comportamiento de v1, cuya paridad está suspendida (05-estado, decisión 54): se reemplaza por la regla nueva.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Tests: última sección seguida de una sección ajena, sección intermedia seguida de una ajena, subencabezados dentro de la sección que sí se conservan, y fields get/set sobre un documento con sección ajena que solo toca sus líneas.
