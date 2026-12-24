FILE:desk/tasks/task-la-cli-queda-como-cliente-sin-componentes-y-el-release-trae-el-servicio.md
---
sldb:
  by: agent
  at: '2026-12-24T17:45:49Z'
  authority: generated
  via: create_document
id: task-la-cli-queda-como-cliente-sin-componentes-y-el-release-trae-el-servicio
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-servicio-y-cli.md
depends_on:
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

# La CLI queda como cliente sin componentes y el release trae el servicio

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-23) aceptó kimun en la JVM como servicio, y (2026-12-24) pidió un Polylith ordenado: bases delgadas y un project por lo que se despliega.

## Goal

_Describe the concrete result this task must produce._

La CLI solo encuentra el proyecto, le habla al servicio e imprime; el paquete instalado trae el jar del servicio y exige Java.

## Scope

_State what is in scope and what is out of scope._

Dentro: bases/cli, projects/cli, release, instalador y docs/v2/08-distribucion.md. Fuera: traer Java dentro del paquete; volver a bb.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/cli-cliente. Se borra la ejecución local, KIMUN_NO_RESIDENT y el uberjar de bb; sin servicio, error tipado con la causa. El release arma el jar desde projects/service. Los tests y el cliente Python usan un KIMUN_RESIDENT_DIR propio y cierran su servicio. Diseño: docs/v2/drafts/diseno-servicio-y-cli.md, corte 5.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

projects/cli no incluye componentes del dominio; el test del paquete instala el release en una carpeta temporal y corre un comando contra su servicio; sin Java, el error lo dice.

FILE:instruccion
Cold-bundle de la tarea task-la-cli-queda-como-cliente-sin-componentes-y-el-release-trae-el-servicio: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
