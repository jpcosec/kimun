FILE:desk/tasks/task-la-logica-de-los-comandos-baja-a-su-componente.md
---
sldb:
  by: agent
  at: '2026-12-24T17:46:09Z'
  authority: generated
  via: create_document
id: task-la-logica-de-los-comandos-baja-a-su-componente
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

# La lógica de los comandos baja a su componente

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-23) aceptó kimun en la JVM como servicio, y (2026-12-24) pidió un Polylith ordenado: bases delgadas y un project por lo que se despliega.

## Goal

_Describe the concrete result this task must produce._

Cada comando solo lee argumentos, llama a un componente y arma la respuesta.

## Scope

_State what is in scope and what is out of scope._

Dentro: los comandos graph, models, code, stores, evaluate, direct, include, fields, sparql, edit y search, y los componentes dueños de su lógica. Fuera: cambiar nombres, opciones, salida o códigos; el servicio.

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/comandos-delgados. Según la tabla de la sección 1 de docs/v2/drafts/diseno-servicio-y-cli.md, comprobando cada destino contra los bricks de hoy: la tabla nombra sdk como destino y sdk ya solo compone, así que lo de graph y evaluate va al componente dueño de su tema. Se mueve, se borra el original y los tests siguen a la función.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

Ningún comando recorre el grafo, abre procesos ni edita texto por su cuenta; la lista de comandos y su ayuda no cambian, comprobado con el test que ya existe.

FILE:instruccion
Cold-bundle de la tarea task-la-logica-de-los-comandos-baja-a-su-componente: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
