FILE:desk/tasks/task-la-sesion-habla-con-graph-store-y-se-borra-enginestore.md
---
sldb:
  by: agent
  at: '2026-12-25T04:37:46Z'
  authority: generated
  via: create_document
id: task-la-sesion-habla-con-graph-store-y-se-borra-enginestore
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

# La sesión habla con graph-store y se borra EngineStore

## Rationale

_Explain why this task exists or the business driver behind it._

Las consultas ya no pasan por el motor. EngineStore quedó como una capa entre la sesión y graph-store que copia el db, la marca y las actividades que la sesión ya tiene o puede tener, con un protocolo de once métodos y dos implementaciones.

## Goal

_Describe the concrete result this task must produce._

La sesión guarda su db una sola vez y publica directo en graph-store; no existe EngineStore ni un motor en memoria.

## Scope

_State what is in scope and what is out of scope._

Dentro: engine.cljc de session y su interface, session.cljc, project-session (elegir y abrir el almacén, reabrir, actualizar), journal (actividades), los motores con nombre de ~/.config/kimun/engines.edn, tests y docs/v2. Fuera: cambiar lo que se guarda en disco, que otros lectores de (:db @state) lean de database, y los contratos DerivedEngine de package-contract.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) El estado de la sesión lleva el almacén abierto (o nada), la marca y las actividades. 2) Sin almacén, la sesión es solo memoria: el mismo camino, sin otra implementación. 3) Lo que solo existe en la sesión sigue sin publicarse. 4) --engine memory, database y auto, --memory, d-backend y los avisos siguen respondiendo igual. 5) Los motores con nombre se van: solo daban otro nombre o carpeta a los dos que hay. 6) d-transact! conserva sus errores. 7) Se borra engine.cljc.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

No queda EngineStore ni make-memory-engine. Los casos vigentes de engine_test, publication_test y engine_multiprocess_test pasan contra la sesión y graph-store. Las líneas de src de session y project-session bajan, con la cifra en el reporte. Con el paquete, primera vez y reapertura no empeoran más de 0,3 s contra main.

FILE:instruccion
Revisión en frío preflight de la tarea task-la-sesion-habla-con-graph-store-y-se-borra-enginestore. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
