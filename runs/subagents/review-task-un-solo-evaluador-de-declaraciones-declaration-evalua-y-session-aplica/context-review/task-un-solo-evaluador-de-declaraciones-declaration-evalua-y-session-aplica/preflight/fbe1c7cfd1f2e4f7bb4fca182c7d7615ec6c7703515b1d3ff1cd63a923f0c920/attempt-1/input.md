FILE:desk/tasks/task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica.md
---
sldb:
  by: agent
  at: '2026-12-25T06:57:39Z'
  authority: generated
  via: save_document_payload
id: task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/analisis-declaraciones-y-lectores-db.md
depends_on:
- task-test-de-paridad-entre-los-dos-evaluadores-de-declaraciones
- task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion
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

# Un solo evaluador de declaraciones: declaration evalúa y session aplica

## Rationale

_Explain why this task exists or the business driver behind it._

Al abrir un proyecto cada archivo de declaraciones se evalúa dos veces, con dos implementaciones del mismo lenguaje que difieren en casos borde. Dejar una sola junta las escrituras de declaraciones en un punto antes de Datomic.

## Goal

_Describe the concrete result this task must produce._

kimun.declaration es el único que evalúa el lenguaje de declaraciones, también en eval!; session convierte cada forma en una op, la aplica y guarda las funciones.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declaration, components/session (eval!, open, las consultas), sus tests y el borrador del análisis. Fuera: la carga de archivos, ya integrada en 286070d1; Datomic; los lectores de la base en otros componentes. Decidido por JP el 2026-12-25: eval rechaza lo mismo que un archivo (ruta de generated fuera del proyecto, :reason en blanco).

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/eval-con-declaration. declaration/interactive crea un contexto sci con los macros de declaration y sin archivo; cada forma que declara entrega su op a :after-load, que en session es say!: la aplica en la base de la sesión, guarda la función que trae y devuelve lo que la base conserva. Una relación de eval no lleva contexto y def-relation equivale a relation. Un handler o un hook usa el mismo camino, así que acepta proposiciones consultadas y nodos escritos como mapa, y su relation llega a la base. Se borran session-impl-fns, vocab-macros-src y make-sci-session de session.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test
- bb test-python
- bb oracle

## Done When

_Name the observable condition that makes the task complete._

session no define macros ni expand-* del lenguaje; view_test.cljc comprueba lo que devuelve una expresión, que una sesión sin escrituras las rechaza, y lo que un handler declara; applied_test.cljc comprueba que la base dice lo mismo que los archivos.

FILE:instruccion
Revisión en frío preflight de la tarea task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
