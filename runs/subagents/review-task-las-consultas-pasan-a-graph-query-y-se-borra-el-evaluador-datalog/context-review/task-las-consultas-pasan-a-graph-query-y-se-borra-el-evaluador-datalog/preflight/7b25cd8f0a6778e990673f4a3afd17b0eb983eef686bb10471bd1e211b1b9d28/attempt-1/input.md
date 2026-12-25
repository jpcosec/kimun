FILE:desk/tasks/task-las-consultas-pasan-a-graph-query-y-se-borra-el-evaluador-datalog.md
---
sldb:
  by: agent
  at: '2026-12-25T03:41:26Z'
  authority: generated
  via: create_document
id: task-las-consultas-pasan-a-graph-query-y-se-borra-el-evaluador-datalog
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-database-datomic.md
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

# Las consultas pasan a graph-query y se borra el evaluador Datalog

## Rationale

_Explain why this task exists or the business driver behind it._

graph-query ya responde lo mismo que el evaluador propio (parity_test), pero nadie lo usa: hoy hay dos formas de responder una consulta. La que queda es la de Datomic.

## Goal

_Describe the concrete result this task must produce._

Toda consulta Datalog de kimun la responde graph-query, y el evaluador y sus índices ya no existen.

## Scope

_State what is in scope and what is out of scope._

Dentro: sesión (d-q, d-pull, q con :find, d-schema), consultas durante la carga de declaraciones conservando lo que hoy se observa, action/hooks, views, scxml, package-contract, los projects que llevan esos bricks, borrar el evaluador e índices de kimun.query.datalog con su test, y docs/v2. Fuera: borrar EngineStore y el motor en memoria (corte siguiente), lo que se guarda en disco, y decidir si una declaración puede consultar al cargar (decisión abierta de JP).

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Cada sesión es dueña de una vista: se crea con la primera consulta, sigue al db de la sesión y se cierra con ella. 2) hooks, views y scxml reciben la función de consulta de quien los llama, en vez de un mapa suelto. 3) La carga de declaraciones consulta una vista del staging, creada solo si alguna declaración consulta, y cerrada al terminar; declare read sigue devolviendo vacío. 4) make-datalog-engine de package-contract conserva su contrato sobre una vista. 5) Se borran evaluador, índices y sus tests; parity_test queda con los resultados esperados escritos en vez de compararse con el evaluador. 6) Medir con el paquete.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

No queda otra forma de responder Datalog que graph-query. Los tests de sesión, hooks, views, scxml y paquetes pasan sin cambiar lo que esperan, salvo las diferencias ya escritas en parity_test. Un proyecto que no consulta no carga la vista. Cerrar una sesión cierra su vista. Con el paquete y contra main: reapertura sin consulta no empeora, y quedan en el diseño la primera consulta, la siguiente y la memoria del servicio.

FILE:instruccion
Revisión en frío preflight de la tarea task-las-consultas-pasan-a-graph-query-y-se-borra-el-evaluador-datalog. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
