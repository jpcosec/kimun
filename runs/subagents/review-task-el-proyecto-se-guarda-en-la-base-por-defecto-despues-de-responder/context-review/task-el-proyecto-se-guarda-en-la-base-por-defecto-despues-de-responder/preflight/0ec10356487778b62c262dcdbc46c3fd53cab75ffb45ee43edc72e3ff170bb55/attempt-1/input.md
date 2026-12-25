FILE:desk/tasks/task-el-proyecto-se-guarda-en-la-base-por-defecto-despues-de-responder.md
---
sldb:
  by: agent
  at: '2026-12-25T01:17:53Z'
  authority: generated
  via: create_document
id: task-el-proyecto-se-guarda-en-la-base-por-defecto-despues-de-responder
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

# El proyecto se guarda en la base por defecto, después de responder

## Rationale

_Explain why this task exists or the business driver behind it._

La base en Datomic existe y reabrir desde ella cuesta como en memoria (6,7 s contra 6,5 s, 2026-12-24), pero solo se usa con --engine database. Para que las consultas lean de ella y se borre el evaluador propio, tiene que estar siempre. Publicar toma varios segundos la primera vez y no puede hacer esperar al comando.

## Goal

_Describe the concrete result this task must produce._

Todo proyecto se guarda en su base sin pedirlo, y ningún comando espera a que se escriba.

## Scope

_State what is in scope and what is out of scope._

Dentro: engine.cljc y session.cljc de session, project-session (opción por defecto y dónde vive la base), workspace y bases/service (esperar lo pendiente al cerrar), doctor, sus tests y docs/v2 06 y el diseño. Fuera: que d-q y d-pull lean de database, borrar el evaluador, EngineStore o el motor en memoria.

## Implementation Path

_Outline the expected implementation route or affected surface._

1) Un solo escritor por base: las publicaciones entran a una cola y se escriben en orden en un hilo propio; el comando responde desde el mapa en memoria. Si hay varias pendientes se escribe solo la última. 2) read-watermark y list-activities no ven una publicación a medias. 3) Cerrar la sesión o detener el servicio espera lo pendiente, con un plazo; si se corta, la próxima apertura rehace la base desde los archivos. 4) La base vive en .kimun/database si el proyecto tiene .kimun/ y si no en el directorio de caché del usuario, por raíz de proyecto, como la caché de lectura: nunca se crea .kimun/. 5) default-engine pasa a :database; --memory y --engine memory siguen; :no-reading y una base tomada por otro proceso siguen en memoria. 6) Un error al publicar no falla el comando: queda en warnings del siguiente y en doctor. 7) Medir con el paquete: primera vez de todas y reapertura, contra main, mediana de tres; y la memoria del servicio.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh
- bb test
- bb lint
- clojure -M:poly check

## Done When

_Name the observable condition that makes the task complete._

Tests: el comando responde antes de que termine la publicación; dos cambios seguidos dejan la base igual a los archivos; cerrar espera lo pendiente; un corte a medio publicar se recupera al reabrir; un proyecto sin .kimun/ queda sin ella. Con el paquete, ni la primera vez ni la reapertura empeoran más de 1 s contra main, con las cifras en el diseño.

FILE:instruccion
Revisión en frío preflight de la tarea task-el-proyecto-se-guarda-en-la-base-por-defecto-despues-de-responder. Reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
