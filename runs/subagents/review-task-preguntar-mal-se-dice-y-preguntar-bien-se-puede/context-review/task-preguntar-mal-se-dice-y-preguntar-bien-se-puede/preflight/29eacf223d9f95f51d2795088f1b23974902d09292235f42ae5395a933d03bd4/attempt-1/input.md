FILE:desk/tasks/task-preguntar-mal-se-dice-y-preguntar-bien-se-puede.md
---
sldb:
  by: agent
  at: '2026-12-25T14:33:02Z'
  authority: generated
  via: create_document
id: task-preguntar-mal-se-dice-y-preguntar-bien-se-puede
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

# Preguntar mal se dice y preguntar bien se puede

## Rationale

_Explain why this task exists or the business driver behind it._

En la segunda prueba de uso, (q {:relation ...}) con una clave equivocada devolvió las 13100 proposiciones, una relación o atributo inexistente dio vacío en eval, declare about --path dio vacío para archivos que el grafo nombra como término, SPARQL muestra nombres que no acepta en una consulta, una ruta relativa a la subcarpeta actual no se encuentra, y las proposiciones propias de un documento salen dos veces.

## Goal

_Describe the concrete result this task must produce._

Una pregunta mal escrita falla diciendo qué estaba mal, y el nombre que kimun muestra en una respuesta sirve para preguntar.

## Scope

_State what is in scope and what is out of scope._

Dentro: q y Datalog en eval, sparql, declare about, search, sus tests y docs/v2/06. Fuera: buscar en el cuerpo de los documentos, que es grep, y las declaraciones de deskops.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falle hoy por cada caso. 2) Una clave desconocida en el mapa de q falla nombrando las válidas. 3) Una relación o atributo que no existe se dice con parecidos, con la misma regla que graph. 4) declare about --path cuenta también el término que es esa misma ruta, marcado como tal, acepta rutas relativas al directorio actual y no repite. 5) SPARQL acepta los nombres que muestra o muestra los que acepta, y la ayuda trae un ejemplo. 6) search sin resultados apunta a grep.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- bb arch
- scripts/check_poly.sh

## Done When

_Name the observable condition that makes the task complete._

Cada caso de la prueba responde bien o falla con un mensaje que dice cómo corregirlo, y un nombre copiado de cualquier respuesta sirve en eval, graph y sparql.

FILE:instruccion
Revisión en frío preflight de la tarea task-preguntar-mal-se-dice-y-preguntar-bien-se-puede. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
