FILE:desk/tasks/task-los-comandos-salen-de-la-cli-a-un-componente-command.md
---
sldb:
  by: agent
  at: '2026-12-24T15:47:54Z'
  authority: generated
  via: create_document
id: task-los-comandos-salen-de-la-cli-a-un-componente-command
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- docs/v2/drafts/diseno-servicio-y-cli.md
depends_on:
- task-dar-vuelta-sdk-cada-brick-aporta-sus-funciones-y-la-base-elige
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

# Los comandos salen de la CLI a un componente command

## Rationale

_Explain why this task exists or the business driver behind it._

JP (2026-12-24): repo como Polylith ordenado. Según la guía, una base expone una API y delega; bases/cli tiene unas 4.100 líneas, y http y mcp llegan a los comandos por ella con una función inyectada.

## Goal

_Describe the concrete result this task must produce._

cli, http y mcp llaman al mismo componente command (argv, entorno y directorio dan el envelope); la base cli queda con entrada, salida y residente.

## Scope

_State what is in scope and what is out of scope._

Dentro: bases/cli, bases/http, bases/mcp, un componente command nuevo, projects y tests. Fuera: cambiar nombres, opciones, salida o códigos de los comandos; el servicio (tareas siguientes); mover la lógica de cada comando a su componente dueño (tarea aparte).

## Implementation Path

_Outline the expected implementation route or affected surface._

Rama refactor/componente-command sobre main con sdk por grupos. Van a command: args, specs, errors, commands/* y la tabla de grupos de main. Se borra la función :run que main inyecta a http y mcp: llaman a la interface de command. Si commands necesita http, mcp o el residente para serve, mcp o resident, esos grupos los agrega la base por argumento, sin que el componente conozca una base. Los tests de componentes que requieren kimun.cli.main pasan a la interface de command. Diseño: docs/v2/drafts/diseno-servicio-y-cli.md, corte 1.

## Validation

_List the checks required before this task can close._

- clojure -M:poly check
- bb lint
- scripts/test_jvm.sh
- bb test

## Done When

_Name the observable condition that makes the task complete._

bases/http y bases/mcp no reciben :run; bases/cli no tiene commands/; ningún test de un componente requiere una base; la lista de comandos y su ayuda son idénticas a las de antes, comprobado con un test.

FILE:instruccion
Cold-bundle de la tarea task-los-comandos-salen-de-la-cli-a-un-componente-command: con el TaskDoc, los rituales del Board, las pills ligadas, los átomos ligados y los archivos que el TaskDoc nombra, reformula el encargo, lista ambigüedades con cita textual y da el DRY-RUN sin ejecutar nada.
