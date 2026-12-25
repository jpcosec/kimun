FILE:desk/tasks/task-el-worker-de-code-eval-es-un-base.md
---
sldb:
  by: agent
  at: '2026-12-25T07:44:33Z'
  authority: generated
  via: create_document
id: task-el-worker-de-code-eval-es-un-base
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

# El worker de code eval es un base

## Rationale

_Explain why this task exists or the business driver behind it._

code eval arranca un proceso propio cuyo punto de entrada (-main) vive dentro del componente command. En Polylith la puerta de un proceso es un base: puesta en un componente, command carga con leer stdin, avisar que está listo y salir del proceso. Además quedan una fachada de errores que no agrega nada y descripciones que nombran componentes que ya no existen. Lo encontró la auditoría del 2026-12-25.

## Goal

_Describe the concrete result this task must produce._

El proceso de code eval arranca desde un base chico, command no tiene ningún punto de entrada, y ninguna descripción del código nombra un brick inexistente.

## Scope

_State what is in scope and what is out of scope._

Dentro: code_mode_worker y su test, quién lo lanza, los projects y deps que lo llevan, command/errors.cljc, y los docstrings que nombran bricks o namespaces inexistentes. Fuera: el protocolo del worker, su aislamiento y su límite de tiempo, el comportamiento de code eval, renombrar bricks.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Base nuevo con el -main y lo que lee y escribe del proceso; la evaluación del pedido queda en un componente, donde ya viva algo parecido. 2) El base entra en los projects que hoy cargan el worker, y el jar del servicio lo sigue pudiendo lanzar. 3) Borrar command/errors.cljc y llamar a errors directo. 4) Un chequeo en bb lint que falle cuando un docstring cite un namespace kimun.* que no existe, y corregir los que salgan.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

No queda ningún -main bajo components/. code eval responde igual con servicio y sin él, también desde el jar. bb lint falla ante un namespace citado que no existe y pasa sobre el repo.

FILE:instruccion
Revisión en frío preflight de la tarea task-el-worker-de-code-eval-es-un-base. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
