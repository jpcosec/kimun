FILE:desk/tasks/task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica.md
---
sldb:
  by: agent
  at: '2026-12-24T20:30:05Z'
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

kimun.declaration es el único evaluador del lenguaje de declaraciones; session convierte sus resultados en ops, las transacta y guarda las funciones.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/declaration, components/session, sus llamadores y los tests de repl.cljc. Fuera: Datomic, los lectores de la base en otros componentes, y cambiar la sintaxis de las declaraciones. Cambia lo que ya ve un proyecto, por confirmar con el dueño: declare read y los paquetes pasan a mostrar las proposiciones de funciones auxiliares importadas (hoy se pierden) y el :how y :by del ns en las definiciones; y con --no-reading o eval se rechazan archivos que hoy session acepta (contexto reservado, ruta de generated fuera del proyecto, :reason en blanco).

## Implementation Path

_Outline the expected implementation route or affected surface._

Pasos 2 a 5 de la sección 'Orden' del borrador. Conducta que queda en los casos donde difieren: la de kimun.declaration (errores :declare/* con archivo y línea, nombres reservados, rutas de generated y :reason en blanco rechazados), salvo cuatro cosas: conservar la :run de los hooks, conservar la :reason de una proposición repetida, que las definiciones hereden :how y :by del ns, y que lo que emite una función auxiliar importada quede en el archivo que la llama con la línea de la llamada (hoy declaration lo pierde). Primero evaluate-file hace esas cuatro y recibe por parámetro las funciones de consulta (query-fns de session); luego load-sources! y ensure-vocab! pasan a read-project más ops; eval! usa los macros de declaration; se borra el evaluador de session/repl.cljc. Los llamadores son los que usan load-sources!, open, reload!, ensure-vocab! o eval! de session. El paso de load-sources! espera que el dueño decida si una declaración puede consultar la base mientras se carga.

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

session no define macros ni expand-* del lenguaje, session/repl.cljc solo tiene help-entries, abrir un proyecto evalúa cada archivo una vez, y el test de paridad queda reemplazado por tests del evaluador único con los mismos casos.

FILE:instruccion
Revisión en frío preflight de la tarea task-un-solo-evaluador-de-declaraciones-declaration-evalua-y-session-aplica. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
