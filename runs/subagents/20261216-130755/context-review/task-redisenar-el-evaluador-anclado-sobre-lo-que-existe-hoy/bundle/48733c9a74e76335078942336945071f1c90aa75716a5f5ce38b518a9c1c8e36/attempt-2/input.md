FILE:desk/tasks/task-redisenar-el-evaluador-anclado-sobre-lo-que-existe-hoy.md
---
sldb:
  by: agent
  at: '2026-12-16T11:25:07Z'
  authority: generated
  via: create_document
id: task-redisenar-el-evaluador-anclado-sobre-lo-que-existe-hoy
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references: []
depends_on: []
pills: []
files: []
pointers: []
task_type: task.docs
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Rediseñar el evaluador anclado sobre lo que existe hoy

## Rationale

_Explain why this task exists or the business driver behind it._

Dueño 2026-12-16 (Plannotator): «Diseñarlo de nuevo sobre lo que existe hoy». Los subcomandos next/check/rel/anchors/anchor add/derive devuelven eval/not-available; el diseño viejo está en docs/archive/v2/09-evaluador-anclado.md y hoy existen declare anchors, operational-value (SHACL), el registro de actividades (K1) y las máquinas SCXML.

## Goal

_Describe the concrete result this task must produce._

Un documento de diseño (borrador en docs/v2/drafts/) del evaluador anclado construido sobre las piezas actuales: qué evalúa, con qué contrato, cómo se relaciona con anchors/operational-value/actividades/SCXML, qué subcomandos quedan y cuáles se retiran; para aprobación del dueño antes de implementar.

## Scope

_State what is in scope and what is out of scope._

Solo diseño (sin código): leer docs/archive/v2/09-evaluador-anclado.md, docs/v2/14, el código de anchoring/declare anchors, ops operational-value, activity y scxml; proponer el contrato. Fuera: implementar.

## Implementation Path

_Outline the expected implementation route or affected surface._



## Validation

_List the checks required before this task can close._

- test -f docs/v2/drafts/diseno-evaluador-anclado.md

## Done When

_Name the observable condition that makes the task complete._

Existe docs/v2/drafts/diseno-evaluador-anclado.md con contrato, mapa a las piezas existentes, subcomandos que quedan/se retiran y preguntas abiertas marcadas; el dueño lo revisó.

FILE:instruccion
Cold-bundle de la tarea task-redisenar-el-evaluador-anclado-sobre-lo-que-existe-hoy: con el TaskDoc, los rituales enrutados por el Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual del input y da el DRY-RUN sin ejecutar nada. No ejecutes nada.

Sección de validación del TaskDoc:
- test -f docs/v2/drafts/diseno-evaluador-anclado.md

