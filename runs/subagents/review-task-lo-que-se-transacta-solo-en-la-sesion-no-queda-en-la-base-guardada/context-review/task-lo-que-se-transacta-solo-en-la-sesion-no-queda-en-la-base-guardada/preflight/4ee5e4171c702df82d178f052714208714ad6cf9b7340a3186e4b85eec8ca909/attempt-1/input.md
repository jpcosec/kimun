FILE:desk/tasks/task-lo-que-se-transacta-solo-en-la-sesion-no-queda-en-la-base-guardada.md
---
sldb:
  by: agent
  at: '2026-12-25T00:41:57Z'
  authority: generated
  via: create_document
id: task-lo-que-se-transacta-solo-en-la-sesion-no-queda-en-la-base-guardada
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

# Lo que se transacta solo en la sesión no queda en la base guardada

## Rationale

_Explain why this task exists or the business driver behind it._

session/transact! dice en su documentación que nada se escribe a disco. Con --engine database sí queda: medido el 2026-12-24, una sesión pasó de 11.511 a 11.513 proposiciones y otro proceso las vio al reabrir. La base se deriva de los archivos, así que guardar algo que no está en ellos la vuelve falsa.

## Goal

_Describe the concrete result this task must produce._

La base guardada contiene solo lo que sale de los archivos del proyecto; lo transactado en la sesión vive y muere con ella.

## Scope

_State what is in scope and what is out of scope._

Dentro: components/session (session.cljc en transact!, engine.cljc) y sus tests. Fuera: las escrituras que sí cambian archivos (apply-incremental!, journal), el motor en memoria y Datomic por defecto.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Test que falla hoy: abrir con la base, transactar en la sesión, cerrar, reabrir y comparar. 2) transact! actualiza la sesión sin publicar. 3) Una publicación posterior causada por un archivo tampoco arrastra lo transactado en la sesión: probarlo. 4) Revisar los demás caminos que llaman apply-delta! y decir en el commit cuáles publican y por qué.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

El test del paso 1 y el del paso 3 pasan, y dentro de la misma sesión d-q sigue viendo lo transactado.

FILE:instruccion
Revisión en frío preflight de la tarea task-lo-que-se-transacta-solo-en-la-sesion-no-queda-en-la-base-guardada. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
