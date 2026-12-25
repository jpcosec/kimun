FILE:desk/tasks/task-http-solo-traduce-entre-la-red-y-los-componentes.md
---
sldb:
  by: agent
  at: '2026-12-25T08:14:49Z'
  authority: generated
  via: create_document
id: task-http-solo-traduce-entre-la-red-y-los-componentes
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

# http solo traduce entre la red y los componentes

## Rationale

_Explain why this task exists or the business driver behind it._

Las vistas schema, graph, lint y ast de http arman sus datos ahí mismo: recorren proyecciones, extraen campos y mezclan problemas de anclas con problemas de links. En Polylith un base no lleva lógica de negocio, solo delega. Así esos datos no los puede usar nadie más y solo se prueban levantando el servidor. Lo encontró la auditoría del 2026-12-25.

## Goal

_Describe the concrete result this task must produce._

Los datos de esas vistas los da un componente y http solo los pone en una respuesta.

## Scope

_State what is in scope and what is out of scope._

Dentro: bases/http (views y lo de routes que esté en el mismo caso), document-fields y doctor, con sus tests. Fuera: rutas, forma de las respuestas y códigos, seguridad del servidor, guardado (ya hecho), exponer los datos en CLI o MCP.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) document-fields da los modelos declarados y los documentos con sus campos y versión, y el documento con sus secciones. 2) doctor da los problemas del proyecto, juntando anclas y links. 3) http llama y responde. 4) Revisar routes con el mismo criterio y mover solo lo que sea lógica, no traducción. 5) Pasar a los componentes los tests que hoy prueban datos por la red, dejando en http los de la respuesta.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

views.cljc no recorre proyecciones, no lee archivos y no arma problemas. Las respuestas de /schema, /graph, /lint y /ast son idénticas a las de antes sobre un mismo proyecto.

FILE:instruccion
Revisión en frío preflight de la tarea task-http-solo-traduce-entre-la-red-y-los-componentes. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
