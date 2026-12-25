FILE:desk/tasks/task-las-interfaces-muestran-solo-lo-que-otro-brick-usa.md
---
sldb:
  by: agent
  at: '2026-12-25T05:51:17Z'
  authority: generated
  via: create_document
id: task-las-interfaces-muestran-solo-lo-que-otro-brick-usa
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/19-polylith.md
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

# Las interfaces muestran solo lo que otro brick usa

## Rationale

_Explain why this task exists or the business driver behind it._

Una búsqueda del 2026-12-25 encontró 116 definiciones públicas en interfaces de 35 bricks que ningún otro brick, script ni paquete nombra. En Polylith la interface es el contrato: lo que sobra obliga a mantenerlo y tapa código muerto. Además poly check da tres avisos 205 por carpetas de fixtures fuera del namespace.

## Goal

_Describe the concrete result this task must produce._

Cada interface expone solo lo que se usa fuera de su brick, el código que solo sostenía lo sobrante ya no está, y poly check no da avisos.

## Scope

_State what is in scope and what is out of scope._

Dentro: interfaces y código muerto de todos los bricks salvo session, declaration y project-session; las carpetas de fixtures de mcp, pdf y typed-document; un chequeo en scripts que impida que vuelva. Fuera: session, declaration y project-session (los trabaja otra tarea), el contrato público para paquetes, y document-model (primera pieza de la spec 16).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Confirmar cada candidato: requires con alias y con :refer, símbolos citados, resolución dinámica, código dentro de strings, lo que ve sci, scripts, resources y paquetes. 2) Lo que solo usa el propio brick sale de la interface y sus tests llaman a la implementación. 3) Lo que no usa nadie se borra, con lo que solo existía para eso; un test que solo probaba eso se va con él. 4) Mover los fixtures. 5) Agregar a bb arch la regla: una definición de interface sin uso fuera de su brick falla, con una lista corta y razonada de excepciones.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- bb arch
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

bb arch falla al agregar una función de interface sin uso y pasa sin ella; poly check termina sin avisos; el reporte dice por brick qué salió, qué se borró y qué quedó como excepción con su razón.

FILE:instruccion
Revisión en frío preflight de la tarea task-las-interfaces-muestran-solo-lo-que-otro-brick-usa. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
