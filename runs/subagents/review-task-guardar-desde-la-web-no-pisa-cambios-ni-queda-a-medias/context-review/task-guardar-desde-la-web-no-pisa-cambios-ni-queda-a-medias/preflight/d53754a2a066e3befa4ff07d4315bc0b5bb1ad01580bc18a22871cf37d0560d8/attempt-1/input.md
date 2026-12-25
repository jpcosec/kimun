FILE:desk/tasks/task-guardar-desde-la-web-no-pisa-cambios-ni-queda-a-medias.md
---
sldb:
  by: agent
  at: '2026-12-25T07:04:28Z'
  authority: generated
  via: create_document
id: task-guardar-desde-la-web-no-pisa-cambios-ni-queda-a-medias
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

# Guardar desde la web no pisa cambios ni queda a medias

## Rationale

_Explain why this task exists or the business driver behind it._

POST /save compara el hash del archivo con el que esperaba el cliente y después escribe sin volver a comprobarlo (bases/http views.cljc): un cambio entre ambos pasos se pierde. Un lote se escribe de a uno y puede quedar a medias, aunque la función dice que es atómica. Además, esa lógica vive en un base, que en Polylith solo delega en componentes. Lo encontró la auditoría del 2026-12-25 y se comprobó en el código.

## Goal

_Describe the concrete result this task must produce._

Un guardado de documentos comprueba y escribe como una sola operación, entera o nada, y http solo la llama.

## Scope

_State what is in scope and what is out of scope._

Dentro: POST /save en http, una operación de guardar proyecciones con hash esperado en project-writer (o el componente que ya tenga la escritura guardada), y sus tests. Fuera: session, declaration, project-session, package-scaffold, los otros endpoints y la interfaz web.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Un test que reproduzca cada falla antes de arreglarla: archivo cambiado entre la comprobación y la escritura, y un lote cuyo segundo documento falla. 2) Guardar el lote con la escritura guardada que ya existe (guarded-save-many!), pasando el hash esperado de cada documento. 3) Comprobar que el hash que recibe el cliente en /graph y el que compara la escritura son el mismo. 4) Conservar la forma de las respuestas y los códigos; :serve/partial-failure desaparece si ya no puede ocurrir.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Los dos tests fallan sin el arreglo y pasan con él. Un lote con un documento viejo o inválido no escribe ninguno y dice cuál fue. Hooks before-write, actividad y recarga siguen ocurriendo. En views.cljc no queda lógica de guardado.

FILE:instruccion
Revisión en frío preflight de la tarea task-guardar-desde-la-web-no-pisa-cambios-ni-queda-a-medias. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
