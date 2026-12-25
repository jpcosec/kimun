FILE:desk/tasks/task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica.md
---
sldb:
  by: agent
  at: '2026-12-25T06:59:36Z'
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

La sesión interactiva todavía define su propia copia de los macros del lenguaje de declaraciones. Los archivos ya los evalúa solo kimun.declaration. Con dos copias, eval y los archivos aceptan cosas distintas, y los handlers perdieron en 286070d1 dos formas de declarar.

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

- bb lint
- bb arch
- scripts/check_poly.sh
- scripts/test_jvm.sh
- bb test
- bb test-python
- bb oracle

## Done When

_Name the observable condition that makes the task complete._

session no define macros ni expand-* del lenguaje; view_test.cljc comprueba lo que devuelve una expresión, que una sesión sin escrituras las rechaza, y lo que un handler declara; applied_test.cljc comprueba que la base dice lo mismo que los archivos.

FILE:instruccion
Cold-bundle de la tarea task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
