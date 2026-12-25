FILE:desk/tasks/task-workspace-y-session-son-duenos-de-su-estado.md
---
sldb:
  by: agent
  at: '2026-12-25T07:15:19Z'
  authority: generated
  via: create_document
id: task-workspace-y-session-son-duenos-de-su-estado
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

# Workspace y session son dueños de su estado

## Rationale

_Explain why this task exists or the business driver behind it._

El base service arma, lee y cambia por dentro el átomo de workspace (grafo de declaraciones, sus stats y la caché de declare read), y tres componentes miran o escriben dentro del mapa de session. En Polylith la implementación de un componente es privada: hoy no se puede cambiar el estado de ninguno de los dos sin tocar a los que lo usan. Lo encontró la auditoría del 2026-12-25 y se comprobó en el código.

## Goal

_Describe the concrete result this task must produce._

Solo workspace conoce la forma de su estado y solo session la del suyo; los demás usan funciones de sus interfaces.

## Scope

_State what is in scope and what is out of scope._

Dentro: workspace, session, bases/service, y las lecturas directas en project-session, journal, session-command, project-writer y doctor. Fuera: bases/http y el guardado web (otra tarea), el protocolo del servicio, partir declaration o command, cambios de comportamiento.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) workspace crea su estado y ofrece leer declare read con caché y aplicar el resultado de agregar o quitar una declaración; el base sigue llamando a command, para no crear un ciclo. 2) El estado propio del servicio (clientes activos, última actividad, turno) se separa del de workspace. 3) session ofrece lo que hoy se saca de su mapa, y los usuarios pasan a esas funciones. 4) Tests en workspace de lo que hoy solo se prueba arrancando el servicio.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Ningún archivo fuera de workspace nombra las claves de su estado, y ninguno fuera de session lee o escribe :state o :ctx de una sesión. poly check, bb arch y la suite completa siguen en verde, y las respuestas de declare read, add y remove no cambian.

FILE:instruccion
Revisión en frío preflight de la tarea task-workspace-y-session-son-duenos-de-su-estado. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
