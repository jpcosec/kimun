FILE:desk/tasks/task-base-y-project-service-en-la-jvm.md
---
sldb:
  by: agent
  at: '2026-12-24T17:45:01Z'
  authority: generated
  via: create_document
id: task-base-y-project-service-en-la-jvm
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-servicio-y-cli.md
depends_on:
- task-los-comandos-salen-de-la-cli-a-un-componente-command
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

# Base y project service en la JVM

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-23) aceptó kimun en la JVM como servicio, y (2026-12-24) pidió un Polylith ordenado: bases delgadas y un project por lo que se despliega.

## Goal

_Describe the concrete result this task must produce._

El proceso residente pasa a ser una base service con su project en la JVM, y la CLI lo lanza, le habla y lo reemplaza cuando es de otra versión.

## Scope

_State what is in scope and what is out of scope._

Dentro: bases/cli, una base service nueva, projects, el componente que lanza procesos y sus tests. Fuera: hilos, flujo, serve, mcp, heartbeat y repl por el socket (tarea siguiente); quitar la ejecución local; el release.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/base-service sobre main con command. resident sale de cli a bases/service (socket, candado, ciclo de vida, caché de sesión), que llama a la interface de command. projects/service lleva esa base y sus componentes. El cliente lanza java con el classpath o jar del project; ping trae versión de protocolo e identidad del build, y si difieren se detiene el servicio tras la petición en curso y se lanza el nuevo. Un servicio por proyecto. Una petición ya enviada que se corta da error tipado y no se repite. Diseño: docs/v2/drafts/diseno-servicio-y-cli.md, cortes 2 y 3.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

bases/cli no tiene resident ni las heurísticas stale-* y resident-misses-group?; un test arranca el servicio en la JVM, le pide un comando y lo detiene; otro comprueba que un build distinto lo reemplaza, y otro que una escritura cortada no se ejecuta dos veces.

FILE:instruccion
Cold-bundle de la tarea task-base-y-project-service-en-la-jvm: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
