FILE:desk/tasks/task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion.md
---
sldb:
  by: agent
  at: '2026-12-24T17:45:26Z'
  authority: generated
  via: create_document
id: task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-servicio-y-cli.md
depends_on:
- task-base-y-project-service-en-la-jvm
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

# Todo comando pasa por el servicio, con flujo y un turno de ejecución

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-23) aceptó kimun en la JVM como servicio, y (2026-12-24) pidió un Polylith ordenado: bases delgadas y un project por lo que se despliega.

## Goal

_Describe the concrete result this task must produce._

serve, mcp, heartbeat, repl, --stdin y el proceso de code eval entran por el socket del servicio, sin abrir otra copia de kimun.

## Scope

_State what is in scope and what is out of scope._

Dentro: protocolo del servicio, base service, http y mcp como adaptadores que el servicio enciende, cliente y projects. Fuera: cambiar rutas, herramientas u opciones; lecturas concurrentes; quitar la ejecución local.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/servicio-flujo. Un hilo por conexión y un solo turno de ejecución; los flujos y la espera de code eval quedan fuera del turno. El protocolo admite respuesta en partes. El cliente de mcp retransmite su stdio; serve enciende el listener y lo apaga al cortar. Los componentes que leen System/getenv o user.dir los reciben por argumento. Diseño: docs/v2/drafts/diseno-servicio-y-cli.md, corte 4.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

projects/http y projects/mcp no existen; un test corre code eval con una función sdk/* dentro del servicio sin bloquearse, otro hace dos peticiones a la vez y otro usa mcp y serve por el socket.

FILE:instruccion
Cold-bundle de la tarea task-todo-comando-pasa-por-el-servicio-con-flujo-y-un-turno-de-ejecucion: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
