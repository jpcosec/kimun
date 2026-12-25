FILE:desk/tasks/task-las-consultas-datalog-tienen-un-brick-sobre-database.md
---
sldb:
  by: agent
  at: '2026-12-25T03:09:10Z'
  authority: generated
  via: create_document
id: task-las-consultas-datalog-tienen-un-brick-sobre-database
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

# Las consultas Datalog tienen un brick sobre database

## Rationale

_Explain why this task exists or the business driver behind it._

Para borrar el evaluador Datalog propio, Datomic tiene que responder d-q y d-pull con el contrato de hoy. Entregarle la consulta tal cual no sirve: Datomic puede llamar cualquier función del classpath (se comprobó con slurp, spit y eval), y devuelve números donde kimun devuelve ids.

## Goal

_Describe the concrete result this task must produce._

Un brick graph-query responde las consultas de kimun con Datomic, con el mismo resultado que el evaluador actual y sin ejecutar funciones fuera de la lista permitida.

## Scope

_State what is in scope and what is out of scope._

Dentro: el brick graph-query, sus tests, los projects que lo llevan y el diseño. Fuera: conectar la sesión, hooks, views, scxml y package-contract; borrar el evaluador, EngineStore o el motor en memoria; cambiar lo que se guarda en disco.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Vista: una base :mem propia por dueño, creada con la primera consulta, puesta al día con las diferencias y cerrada con su dueño; lleva como atributos reales los de kimun-schema sin los *-edn. 2) Lista permitida, la misma de hoy, aplicada antes de llamar a Datomic en :where (también dentro de not, or y sus variantes), en :find y en las reglas que llegan por :in; lo desconocido se rechaza con error tipado. 3) Traducción: ids como strings, lookup refs, formas de :find, pull. 4) subclass* y types/matches-term? como reglas sobre :term/ancestor. 5) Errores :datalog/*. 6) Atributo desconocido: vacío, como hoy.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

Un test corre todas las consultas del repo (tests, docs, resources y paquetes) contra el evaluador actual y contra graph-query y dan lo mismo, salvo diferencias escritas una por una en el test. Otro comprueba que slurp, spit, eval, métodos de Java y constructores se rechazan en cada posición donde una consulta puede llamar algo, sin efecto. Medido: primera consulta y consulta después de un cambio en este repo.

FILE:instruccion
Revisión en frío preflight de la tarea task-las-consultas-datalog-tienen-un-brick-sobre-database. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
