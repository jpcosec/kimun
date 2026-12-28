# Tarea task-un-id-abreviado-nombra-la-misma-proposicion-en-toda-forma-que-recibe-un-id-y-kimun-no-contesta-nunca para executor

Agente: deskops-e-8db079e1fa85
Rama: deskops/deskops-e-8db079e1fa85
Copia de trabajo: .worktrees/deskops-e-8db079e1fa85
run_dir: runs/subagents/run-deskops-e-8db079e1fa85

## Entrega

Trabaja solo en esta tarea, commitea en tu rama los archivos que cambies, no hagas push.
El cierre y el avance del ciclo de vida los decide deskops.

## Tarea

---
sldb:
  by: agent
  at: '2026-12-28T14:08:26Z'
  authority: generated
  via: create_document
id: task-un-id-abreviado-nombra-la-misma-proposicion-en-toda-forma-que-recibe-un-id-y-kimun-no-contesta-nunca
status: draft
summary: ''
tags: []
current_node: ritual-execution
history: []
references:
- runs/agente-nuevo/2026-12-28-quinta-corrida.md
- docs/v2/06-superficies-y-cli.md
depends_on: []
pills: []
files: []
pointers: []
task_type: task.code
inherits_from: []
inherit_acceptance_context: false
atoms: []
---

# Un id abreviado nombra la misma proposición en toda forma que recibe un id, y kimun no contesta «nunca se dijo» de algo que se dijo

## Rationale

_Explain why this task exists or the business driver behind it._

Quinta corrida del agente nuevo (runs/agente-nuevo/2026-12-28-quinta-corrida.md): (certainty "prop:b2db2b871cde"), con el id de 12 caracteres que las respuestas en texto muestran, contesta :never-said, que es falso; con el id completo contesta :not-said y la historia. La ayuda dice «ID: whole or shortened» y solo vale para declare about --proposition. Además assert-prop con cadenas falla con graph/bad-object-kind sin decir qué pasar, y check NAME --context C sale 0 con :value :unknown y :shapes [] trayendo dentro de :results una violación de una regla de otro contexto.

## Goal

_Describe the concrete result this task must produce._

Toda forma y comando que recibe el id de una proposición acepta el id abreviado que kimun muestra (6 caracteres o más) y resuelve la misma proposición, también una que ya no se dice; si varios coinciden contesta proposition/ambiguous con los candidatos, y solo contesta :never-said cuando ninguna publicación ni la sesión la tienen. El error de assert-prop con una cadena dice qué se esperaba y cómo escribirlo. La respuesta de check para un contexto sin reglas propias no trae resultados de reglas que no son de ese contexto, o dice de cuál contexto son.

## Scope

_State what is in scope and what is out of scope._

Dentro: la resolución de ids en certainty, backing, backing-without, operational-value, declare about/without y las demás formas del catálogo que reciben un id de proposición; el mensaje de assert-prop; la respuesta de check; la ayuda y tests. Fuera: qué hechos ve una regla de un contexto (decisión de JP, D9: check sigue juzgando con los hechos de todos los contextos), el texto de eval/doctor, y cualquier atributo de sentido o verdad.

## Implementation Path

_Outline the expected implementation route or affected surface._

Leer runs/agente-nuevo/2026-12-28-quinta-corrida.md. Reproducir los tres puntos sobre el ejemplo armado con docs/v2/tests/agente-nuevo/armar.sh; lo que no se reproduzca se informa y no se toca. Tests primero. Reusar la resolución de prefijos que ya tiene declare about --proposition (una sola función para todas las formas). El componente command está en el tope de tamaño del lint: lo nuevo va en el componente dueño, no ahí.

## Validation

_List the checks required before this task can close._

- scripts/test_jvm.sh kimun.cli kimun.command kimun.surface kimun.sdk kimun.support kimun.declaration-files kimun.graph kimun.shacl kimun.errors kimun.service
- bb lint

## Done When

_Name the observable condition that makes the task complete._

Sobre el ejemplo, (certainty "prop:b2db2b871cde") contesta lo mismo que con el id completo; cada punto tiene su test y su salida antes y después en el informe.

## Contexto

References:
- runs/agente-nuevo/2026-12-28-quinta-corrida.md
- docs/v2/06-superficies-y-cli.md

## Rito

---
id: ritual-execution
steps: []
tags:
- workspace:desk
---

# Execution ritual

Review the board, bind the relevant pills, keep scope tight, and implement only the active task for kimun.
